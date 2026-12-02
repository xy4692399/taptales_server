with open("D:/codex/taptales/custom/back/src/main/java/com/taptales/service/WxPayService.java", "rb") as f:
    src = f.read()

tap_idx = src.find(b"TapTales")
chunk = src[tap_idx:tap_idx+40]
print("Source hex around TapTales:")
for i in range(0, len(chunk), 16):
    h = chunk[i:i+16].hex()
    a = "".join(chr(b) if 32<=b<127 else "." for b in chunk[i:i+16])
    print(f"  {i:04x}: {h}  {a}")
print()

# Parse: all four escapes have DOUBLE backslashes
# Java: \\\\ -> \\ (one backslash), then uXXXX is literal
# Result string value: TapTales\\u56e2\\u8d2d\\u6d3b\\u52a8 (each \\uXXXX = 6 ASCII chars)
desc_val = b"TapTales" + b"\\\\u56e2" + b"\\\\u8d2d" + b"\\\\u6d3b" + b"\\\\u52a8"
print("Desc value bytes:", len(desc_val), desc_val)

body = b'{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"' + desc_val + b'","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("Body len:", len(body), "(log says 312)")

from cryptography.hazmat.primitives.serialization import load_pem_private_key
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding as asym_padding
import base64

with open("D:/codex/taptales/custom/back/cert/apiclient_key.pem", "rb") as f:
    key = load_pem_private_key(f.read(), password=None)

sign_str = b"POST\nhttps://api.mch.weixin.qq.com/v3/pay/transactions/jsapi\n1793586114\nZIN6aZyPL03Juh60VzGDE5LfTcxCcF1\n" + body + b"\n"
print("SignStr len:", len(sign_str), "(log says 418)")

sig = key.sign(sign_str, asym_padding.PKCS1v15(), hashes.SHA256())
my_sig = base64.b64encode(sig).decode()
print("My sig:", my_sig[:60])
print("Log sig: j3vOHMUXWVKL3IqX4xe5WXSgHHzWknLSkbc18k")
print("Match:", my_sig.startswith("j3vOHM"))
