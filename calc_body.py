# Build the EXACT body that Java WxPayService produces
# From hex dump: source has \\u56e2 (double backslash), \u8d2d (single backslash), \\u6d3b, \\u52a8
# Java compiles:
#   \\u56e2 -> \\u56e2 in string (6 ASCII bytes: 5C 75 35 36 65 32)
#   \u8d2d -> 购 in string (3 UTF-8 bytes: E8 B8 2D)
#   \\u6d3b -> \\u6d3b in string (6 ASCII bytes)
#   \\u52a8 -> \\u52a8 in string (6 ASCII bytes)

# Build desc value bytes exactly
desc_bytes = bytearray()
desc_bytes.extend(b"TapTales")          # 8 bytes: ASCII
desc_bytes.extend(b"\\u56e2")           # 6 bytes: literal backslash-u-5-6-e-2
desc_bytes.extend("购".encode("utf-8"))  # 3 bytes: UTF-8 for U+8D2D
desc_bytes.extend(b"\\u6d3b")           # 6 bytes
desc_bytes.extend(b"\\u52a8")           # 6 bytes
print("Desc bytes:", len(desc_bytes), desc_bytes)

# Build full body
body = b'{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"' + desc_bytes + b'","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("Body len:", len(body), "(log says 312)")

# Also compute signStr
sign_str = b"POST\nhttps://api.mch.weixin.qq.com/v3/pay/transactions/jsapi\n1793586114\nZIN6aZyPL03Juh60VzGDE5LfTcxCcF1\n" + body + b"\n"
print("SignStr len:", len(sign_str), "(log says 418)")
print()

from cryptography.hazmat.primitives.serialization import load_pem_private_key
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding as asym_padding
import base64

with open("D:/codex/taptales/custom/back/cert/apiclient_key.pem", "rb") as f:
    key = load_pem_private_key(f.read(), password=None)

sig = key.sign(sign_str, asym_padding.PKCS1v15(), hashes.SHA256())
print("My sig:", base64.b64encode(sig).decode()[:80])
print("Log sig: j3vOHMUXWVKL3IqX4xe5WXSgHHzWknLSkbc18k/WfAXb4C1oL/3z07pMvY9X+")
print("Match:", base64.b64encode(sig).decode().startswith("j3vOHM"))
