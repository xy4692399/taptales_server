with open("D:/codex/taptales/custom/back/src/main/java/com/taptales/service/WxPayService.java", "rb") as f:
    src = f.read()
idx = src.find(b"TapTales")
end = src.find(b'\\"', idx)
desc_source = src[idx:end]
print("Desc source bytes:", len(desc_source))
print("Hex:", desc_source.hex())
result = bytearray()
i = 0
while i < len(desc_source):
    if desc_source[i] == 0x5C:
        if i + 1 < len(desc_source) and desc_source[i+1] == 0x5C:
            result.append(0x5C)
            i += 2
        else:
            result.append(desc_source[i])
            i += 1
    else:
        result.append(desc_source[i])
        i += 1
print("Compiled desc:", bytes(result))
print("Compiled desc bytes:", len(result))
body = bytearray()
body.extend(b"{\"appid\":\"wx46b9c40eef053412\"}")
body.extend(b",\"mchid\":\"1001453655\"")
body.extend(b",\"description\":\"")
body.extend(result)
body.extend(b"\",\"out_trade_no\":\"TT2026110210153000001\"")
body.extend(b",\"notify_url\":\"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify\"")
body.extend(b",\"amount\":{\"total\":10,\"currency\":\"CNY\"}")
body.extend(b",\"payer\":{\"openid\":\"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t\"}}")
print("Body bytes:", len(body))
