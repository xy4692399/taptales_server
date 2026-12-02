path = r"D:\codex\taptales\custom\back\src\main\java\com\taptales\service\WxPayService.java"
with open(path, "r", encoding="utf-8") as f:
    lines = f.readlines()

# Insert debug logs after line 46 (0-indexed: 45) and before the try block
# Line 46 is: + ",serial_number=\"" + config.getCertSerialNumber() + "\"";
# We want to add prints after the auth variable is built

# Find the line with "serial_number"
for i, line in enumerate(lines):
    if "serial_number" in line and "getCertSerialNumber" in line:
        # Insert after this line
        indent = "        "
        lines.insert(i+1, indent + 'System.out.println("[WX] body bytes=" + body.length());\n')
        lines.insert(i+2, indent + 'System.out.println("[WX] body=" + body);\n')
        lines.insert(i+3, indent + 'System.out.println("[WX] signStr bytes=" + signStr.length());\n')
        lines.insert(i+4, indent + 'System.out.println("[WX] sig=" + sig);\n')
        lines.insert(i+5, indent + 'System.out.println("[WX] auth=" + auth);\n')
        break

with open(path, "w", encoding="utf-8") as f:
    f.writelines(lines)
print("done")
