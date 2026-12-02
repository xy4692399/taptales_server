body = '{"appid":"wx46b9c40eef053412","mchid":"1001453655","description":"TapTales\\\\u56e2\\\\u8d2d\\\\u6d3b\\\\u52a8","out_trade_no":"TT2026110210153000001","notify_url":"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify","amount":{"total":10,"currency":"CNY"},"payer":{"openid":"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t"}}'
print("Body length:", len(body))
print("Position 58 char:", repr(body[58]))
print("Position 57-62:", repr(body[57:63]))
print()
# Count each field precisely
import re
# Find all key-value pairs
fields = re.findall(r'"([^"]+)":"([^"]*)"', body)
print("Fields found:")
for k, v in fields:
    print(f"  {k}: {v} ({len(v)} chars)")
print()
# Count braces/brackets/commas
non_field = len(body) - sum(len(k)+len(v)+4 for k,v in fields)  # +4 for :"
print("Non-field chars (braces, commas, colons, quotes):", non_field)
print("Total:", sum(len(k)+len(v)+4 for k,v in fields) + non_field)
