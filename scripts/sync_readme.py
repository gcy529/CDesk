#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
从简体 README.md 同步生成英文 README.en.md 与繁体 README.zh-TW.md。

用法：
  python3 scripts/sync_readme.py              # 生成/更新英文 + 繁体两份
  python3 scripts/sync_readme.py --lang en    # 只生成英文
  python3 scripts/sync_readme.py --lang zh-TW # 只生成繁体
  python3 scripts/sync_readme.py --dry-run    # 只打印，不写文件
  python3 scripts/sync_readme.py --model spark-x2.6  # 指定翻译模型

翻译走自建 ai 网关（OpenAI/Anthropic 兼容端点），密钥从密钥文件读取，
密钥文件默认在仓库根上一级的 ai_gateway_key.txt，也可用 --key-file 指定。

设计：按 Markdown 标题分节，每节内代码块用占位符保护（不翻译），
其余文字整节翻译，翻译后还原占位符。保留全部 Markdown 格式、URL、
图片路径、表格结构、专有名词。
"""

import argparse
import json
import os
import re
import sys
import time
import urllib.request
import urllib.error

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_KEY_FILE = os.path.join(REPO_ROOT, "..", "ai_gateway_key.txt")

LANGS = {
    "en":    {"file": "README.en.md",    "name": "英文", "target": "English"},
    "zh-TW": {"file": "README.zh-TW.md", "name": "繁体中文", "target": "Traditional Chinese (Taiwan)"},
}

CODE_PLACEHOLDER = "<<<CODE_{}>>>"


def protect_code(text):
    """把代码块替换为占位符，返回 (处理后文本, 代码块列表)。"""
    blocks = []
    def repl(m):
        blocks.append(m.group(0))
        return CODE_PLACEHOLDER.format(len(blocks) - 1)
    return re.sub(r"```.*?```", repl, text, flags=re.DOTALL), blocks


def restore_code(text, blocks):
    """把占位符还原为原始代码块。"""
    for i, b in enumerate(blocks):
        text = text.replace(CODE_PLACEHOLDER.format(i), b)
    return text


def parse_key_file(path):
    """解析密钥文件：端点(base_url) / 协议 / api_key 三行。"""
    info = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if not line or ":" not in line:
                continue
            k, v = line.split(":", 1)
            info[k.strip()] = v.strip()
    base_url = info.get("端点(base_url)") or info.get("base_url")
    api_key = info.get("api_key")
    if not base_url or not api_key:
        raise SystemExit("密钥文件缺少端点或 api_key 字段：%s" % path)
    return base_url, api_key


def translate_block(client, text, target_lang, model, max_retries=4):
    """调用 ai 网关翻译一段文本，返回译文。失败自动重试。"""
    prompt = (
        "你是专业技术文档翻译。将下面的 Markdown 文档片段翻译成%s。\n"
        "严格要求：\n"
        "1. 完整保留所有 Markdown 格式（标题 #、表格 |、列表 -、链接 []()、图片 <img>、粗体 **、代码块占位符 <<<CODE_n>>> 等）原样不动。\n"
        "2. 所有 URL、图片路径、版本号、群号、专有名词、品牌名、文件名保持原样，不翻译。\n"
        "3. 占位符 <<<CODE_n>>> 必须原样保留，不得改动或删除。\n"
        "4. 只翻译自然语言文字，不要输出任何解释、前后缀或额外说明。\n"
        "5. 直接输出翻译后的完整片段。\n\n"
        "待翻译片段：\n%s"
    ) % (target_lang, text)

    body = json.dumps({
        "model": model,
        "max_tokens": 8000,
        "messages": [{"role": "user", "content": prompt}],
    }).encode("utf-8")

    url = client["base_url"].rstrip("/") + "/v1/messages"
    headers = {
        "x-api-key": client["api_key"],
        "anthropic-version": "2023-06-01",
        "content-type": "application/json",
    }

    last_err = None
    for attempt in range(max_retries):
        try:
            req = urllib.request.Request(url, data=body, headers=headers, method="POST")
            with urllib.request.urlopen(req, timeout=180) as resp:
                data = json.loads(resp.read().decode("utf-8"))
            # 思考型模型会先出 thinking 块，正文是 type=text 的块，全部拼接
            texts = [b.get("text", "") for b in data.get("content", []) if b.get("type") == "text"]
            result = "".join(texts).strip()
            if result:
                return result
            raise ValueError("响应只有 thinking 没有正文（token 可能不够）")
        except urllib.error.HTTPError as e:
            last_err = "HTTP %s %s" % (e.code, e.read().decode("utf-8", "ignore")[:200])
        except Exception as e:
            last_err = str(e)
        if attempt < max_retries - 1:
            time.sleep(3 * (attempt + 1))
    raise SystemExit("翻译失败（%s）：%s" % (target_lang, last_err))


def translate_readme(src_text, target_lang_info, client, model, dry_run=False):
    """翻译整篇 README（一次请求），返回译文。

    整篇翻译比逐节串行更省时、译文更连贯，也避免后台执行超时被杀。
    代码块用占位符保护，翻译后还原。"""
    protected, blocks = protect_code(src_text)
    translated = translate_block(client, protected, target_lang_info["target"], model)
    # 校验：所有占位符都还在才能还原，否则说明模型漏抄占位符、代码块会丢
    missing = [i for i in range(len(blocks)) if CODE_PLACEHOLDER.format(i) not in translated]
    if missing:
        raise SystemExit("译文丢失了代码块占位符 %s，请重跑（模型漏抄占位符）" % missing)
    return restore_code(translated, blocks)


def main():
    ap = argparse.ArgumentParser(description="从简体 README 同步生成英文/繁体说明")
    ap.add_argument("--lang", default="both", choices=["en", "zh-TW", "both"])
    ap.add_argument("--model", default="spark-x2.6")
    ap.add_argument("--key-file", default=DEFAULT_KEY_FILE)
    ap.add_argument("--dry-run", action="store_true")
    args = ap.parse_args()

    src_path = os.path.join(REPO_ROOT, "README.md")
    with open(src_path, encoding="utf-8") as f:
        src_text = f.read()

    key_path = os.path.abspath(args.key_file)
    if not os.path.exists(key_path):
        raise SystemExit("找不到密钥文件：%s（用 --key-file 指定）" % key_path)
    base_url, api_key = parse_key_file(key_path)
    client = {"base_url": base_url, "api_key": api_key}

    langs = []
    if args.lang in ("en", "both"):
        langs.append(LANGS["en"])
    if args.lang in ("zh-TW", "both"):
        langs.append(LANGS["zh-TW"])

    for info in langs:
        dst = translate_readme(src_text, info, client, args.model, args.dry_run)
        if args.dry_run:
            print("==== %s 译文预览 ====" % info["name"])
            print(dst)
            print("==== 预览结束 ====")
        else:
            dst_path = os.path.join(REPO_ROOT, info["file"])
            with open(dst_path, "w", encoding="utf-8") as f:
                f.write(dst)
            print("已写入 %s（%d 字节）" % (info["file"], len(dst.encode("utf-8"))))


if __name__ == "__main__":
    main()
