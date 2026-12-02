from cryptography.hazmat.primitives.serialization import load_pem_private_key
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding as asym_padding
import base64

with open("D:/codex/taptales/custom/back/cert/apiclient_key.pem", "rb") as f:
    key = load_pem_private_key(f.read(), password=None)

# Try different body variants to find which one produces the log signature
# Log sig starts with: j3vOHM...
# Log body chars: 312, signStr chars: 418

# variant 1: all literal \\u escapes (ASCII, 6 bytes each)
desc1 = "TapTales\\\\u56e2\\\\u8d2d\\\\u6d3b\\\\u52a8"
body1 = '{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"' + desc1 + '","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("V1 chars:", len(body1), "body bytes:", len(body1.encode("utf-8")))

# variant 2: mix - \\\\u56e2, \u8d2d (real char), \\\\u6d3b, \\\\u52a8
desc2 = "TapTales\\\\u56e2\u8d2d\\\\u6d3b\\\\u52a8"
body2 = '{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"' + desc2 + '","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("V2 chars:", len(body2), "body bytes:", len(body2.encode("utf-8")))

# variant 3: all real Chinese chars
desc3 = "TapTales\u56e2\u8d2d\u6d3b\u52a8"
body3 = '{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"' + desc3 + '","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("V3 chars:", len(body3), "body bytes:", len(body3.encode("utf-8")))

# Log says body=312 chars. Let me check which variant is closest
# V1: 311 chars, V2: 312 chars, V3: 291 chars
# V2 matches! Let me compute the signature for V2
print()
print("V2 matches log body chars=312!")
print("V2 body:", body2[:100])

# But wait - V2 has a mix of literal \\u and real Chinese chars
# In the HTTP body, V2's description field contains:
# TapTales\\u56e2购\\u6d3b\\u52a8
# Where \\u56e2 is 6 ASCII bytes and 购 is 3 UTF-8 bytes
# So the HTTP body bytes != chars for V2

# The Java log prints body.length() which is CHARS, not bytes
# But the signature is computed over UTF-8 BYTES
# So I need to sign over body2.encode("utf-8"), not body2 itself

for name, body in [("V1", body1), ("V2", body2), ("V3", body3)]:
    sign_str = "POST\nhttps://api.mch.weixin.qq.com/v3/pay/transactions/jsapi\n1793586114\nZIN6aZyPL03Juh60VzGDE5LfTcxCcF1\n" + body + "\n"
    sig = key.sign(sign_str.encode("utf-8"), asym_padding.PKCS1v15(), hashes.SHA256())
    sig_b64 = base64.b64encode(sig).decode()
    print(f"{name} sig starts: {sig_b64[:20]}  (log: j3vOHM...)  match: {sig_b64.startswith('j3vOHM')}")
