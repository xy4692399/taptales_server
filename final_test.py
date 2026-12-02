from cryptography.hazmat.primitives.serialization import load_pem_private_key
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding as asym_padding
import base64

with open("D:/codex/taptales/custom/back/cert/apiclient_key.pem", "rb") as f:
    key = load_pem_private_key(f.read(), password=None)

# EXACT body from log (312 chars, all ASCII so 312 bytes too)
body = '{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"TapTales\\\\u56e2\\\\u8d2d\\\\u6d3b\\\\u52a8","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("Body chars:", len(body), "bytes:", len(body.encode("utf-8")))

# signStr
sign_str = "POST\nhttps://api.mch.weixin.qq.com/v3/pay/transactions/jsapi\n1793586114\nZIN6aZyPL03Juh60VzGDE5LfTcxCcF1\n" + body + "\n"
print("SignStr chars:", len(sign_str), "bytes:", len(sign_str.encode("utf-8")))

sig = key.sign(sign_str.encode("utf-8"), asym_padding.PKCS1v15(), hashes.SHA256())
print("My sig:", base64.b64encode(sig).decode())
print()
print("Log sig: j3vOHMUXWVKL3IqX4xe5WXSgHHzWknLSkbc18k/WfAXb4C1oL/3z07pMvY9X+uZMaG1edSL47XGAMi7jXin1v0TQLuRvKX/gj3Nvr1NfLJ6FioZP34XILGxmQNcIqe2RmGLGwNvvxJhrs7r6ChNLdA0t1aHrpFh1U2dDaezgYHNDxOd12493KWL+wI9E1JX6XTi0vww+fnNbJrOutrkrv+dyeurdMqkH016bC+DQkAvy/GJy1nhIFELfYBt7aQ98h6VibTuZdtX0wzbxnpxCveLZ4EEkJMTQieznRmGLGwNvvxJhrs7r6ChNLdA0t1aHrpFh1U2dDaezgYHNDxOd12493KWL+wI9E1JX6XTi0vww+fnNbJrOutrkrv+dyeurdMqkH016bC+DQkAvy/GJy1nhIFELfYBt7aQ98h6VibTuZdtX0w==")
