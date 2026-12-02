from cryptography.hazmat.primitives.serialization import load_pem_private_key
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding as asym_padding
import base64, re

with open("D:/codex/taptales/custom/back/cert/apiclient_key.pem", "rb") as f:
    key = load_pem_private_key(f.read(), password=None)

# Read the actual yml to get the exact api-v3-key (no trailing spaces)
with open("D:/codex/taptales/custom/back/src/main/resources/application-dev.yml", encoding="utf-8") as f:
    content = f.read()
m = re.search(r"api-v3-key:\s*(\S+)", content)
api_v3_key = m.group(1)
print("APIv3 key from yml:", repr(api_v3_key), "len:", len(api_v3_key))

# Also check notify_url from yml
m2 = re.search(r"notify-url:\s*(\S+)", content)
notify_url = m2.group(1)
print("notify_url from yml:", repr(notify_url))

# Now test with the ACTUAL notify_url
body = '{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"TapTales\\u56e2\\u8d2d\\u6d3b\\u52a8","out_trade_no":"TT2026110210153000001","notify_url":"' + notify_url + '","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("Body len:", len(body.encode("utf-8")))

# Try to sign and see
sign_str = "POST\nhttps://api.mch.weixin.qq.com/v3/pay/transactions/jsapi\n1793586114\nZIN6aZyPL03Juh60VzGDE5LfTcxCcF1\n" + body + "\n"
print("SignStr len:", len(sign_str.encode("utf-8")))

sig = key.sign(sign_str.encode("utf-8"), asym_padding.PKCS1v15(), hashes.SHA256())
print("My sig first 40:", base64.b64encode(sig).decode()[:40])
print()
print("Log sig first 40: j3vOHMUXWVKL3IqX4xe5WXSgHHzWknLSkb")
print()
print("MATCH:", base64.b64encode(sig).decode().startswith("j3vOHM"))
