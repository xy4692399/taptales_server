from cryptography.hazmat.primitives.serialization import load_pem_private_key
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.asymmetric import padding as asym_padding
import base64, json, time, os, re, urllib.request

with open(r'D:/codex/taptales/custom/back/cert/apiclient_key.pem', 'rb') as f:
    key = load_pem_private_key(f.read(), password=None)

with open(r'D:/codex/taptales/custom/back/src/main/resources/application-dev.yml', encoding='utf-8') as f:
    yml = f.read()
mch_id = re.search(r'mch-id:\s*(\S+)', yml).group(1)
app_id = re.search(r'app-id:\s*(\S+)', yml).group(1)
cert_serial = re.search(r'cert-serial-number:\s*(\S+)', yml).group(1)
notify_url = re.search(r'notify-url:\s*(\S+)', yml).group(1)
print('mch=%s app=%s serial=%s' % (mch_id, app_id, cert_serial))
print('notify=%s' % notify_url)

timestamp = str(int(time.time()))
nonce = base64.b64encode(os.urandom(32)).decode().replace('/','a').replace('+','b')[:32]

body = json.dumps({
    'appid': app_id, 'mchid': mch_id,
    'description': 'TapTales\u56e2\u8d2d\u6d3b\u52a8',
    'out_trade_no': 'TTTEST' + timestamp,
    'notify_url': notify_url,
    'amount': {'total': 1, 'currency': 'CNY'},
    'payer': {'openid': 'oTestOpenid123'}
}, separators=(',',':'), ensure_ascii=False)
body_bytes = body.encode('utf-8')
print('body len: %d bytes' % len(body_bytes))

sign_str = 'POST\n/v3/pay/transactions/jsapi\n' + timestamp + '\n' + nonce + '\n' + body + '\n'
print('signStr:\n%s' % repr(sign_str))

sig = key.sign(sign_str.encode('utf-8'), asym_padding.PKCS1v15(), hashes.SHA256())
sig_b64 = base64.b64encode(sig).decode()
print('signature: %s' % sig_b64)

auth = 'WECHATPAY2-SHA256-RSA2048 mchid="%s",nonce_str="%s",timestamp="%s",signature="%s",serial_number="%s"' % (mch_id, nonce, timestamp, sig_b64, cert_serial)
print('Auth: %s' % auth)

url = 'https://api.mch.weixin.qq.com/v3/pay/transactions/jsapi'
req = urllib.request.Request(url, data=body_bytes, method='POST')
req.add_header('Content-Type', 'application/json; charset=utf-8')
req.add_header('Authorization', auth)
req.add_header('Accept', 'application/json')
try:
    resp = urllib.request.urlopen(req)
    print('STATUS: %d' % resp.status)
    print('BODY: %s' % resp.read().decode())
except urllib.error.HTTPError as e:
    print('STATUS: %d' % e.code)
    print('BODY: %s' % e.read().decode())
except Exception as e:
    print('ERROR: %s' % e)
