path = r"D:\codex\taptales\custom\back\src\main\java\com\taptales\service\WxPayService.java"
with open(path, "r", encoding="utf-8") as f:
    lines = f.readlines()

# Find and replace the debug block
for i, line in enumerate(lines):
    if "System.out.println" in line and "[WX]" in line:
        lines[i] = '        System.out.println("[WX] === START ===");\n'
        lines.insert(i+1, '        System.out.println("[WX] signStr=\n" + signStr);\n')
        lines.insert(i+2, '        System.out.println("[WX] body=\n" + body);\n')
        lines.insert(i+3, '        System.out.println("[WX] sig=\n" + sig);\n')
        lines.insert(i+4, '        System.out.println("[WX] auth=\n" + auth);\n')
        lines.insert(i+5, '        System.out.println("[WX] === END ===");\n')
        # Also add response log
        for j in range(i+6, len(lines)):
            if 'String respBody' in lines[j] and 'httpsPost' in lines[j]:
                lines.insert(j+1, '        System.out.println("[WX] respBody=\n" + respBody);\n')
                break
        break

with open(path, "w", encoding="utf-8") as f:
    f.writelines(lines)
print("done")
