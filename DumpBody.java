import java.io.*;
public class DumpBody {
    public static void main(String[] args) throws Exception {
        // Read WxPayService.java source and simulate the body construction
        byte[] src = new byte[10000];
        try (FileInputStream fis = new FileInputStream("D:/codex/taptales/custom/back/src/main/java/com/taptales/service/WxPayService.java")) {
            fis.read(src);
        }
        
        // Find "description" and extract the literal string value
        String srcStr = new String(src, "UTF-8");
        int descIdx = srcStr.indexOf("\"description\"");
        // Find TapTales after description
        int tapIdx = srcStr.indexOf("TapTales", descIdx);
        // Find the closing \\" after the desc value
        int endIdx = srcStr.indexOf("\\\"", tapIdx + 8);
        String descSource = srcStr.substring(tapIdx, endIdx);
        System.out.println("Desc source literal: " + descSource);
        System.out.println("Desc source length: " + descSource.length());
        
        // In Java, this source literal would compile to a string value.
        // Let's figure out what that string value is by processing escapes.
        // We know: \\\\ -> \\, \\uXXXX -> char
        // But we need to know EXACTLY what the Java compiler does.
        // Let's just print the bytes
        System.out.println("Desc source bytes:");
        for (int i = 0; i < descSource.length(); i++) {
            char c = descSource.charAt(i);
            System.out.printf("%02x ", (int) c);
        }
        System.out.println();
        
        // Now build the body as Java would
        // The source has these chars between the quotes after "description":"
        // Let's simulate Java compilation
        StringBuilder descValue = new StringBuilder();
        for (int i = 0; i < descSource.length(); i++) {
            char c = descSource.charAt(i);
            if (c == '\\') {
                if (i + 1 < descSource.length() && descSource.charAt(i+1) == '\\') {
                    descValue.append('\\');
                    i++;
                } else if (i + 5 < descSource.length() && descSource.charAt(i+1) == 'u') {
                    String hex = descSource.substring(i+2, i+6);
                    descValue.append((char) Integer.parseInt(hex, 16));
                    i += 5;
                } else {
                    descValue.append(c);
                }
            } else {
                descValue.append(c);
            }
        }
        String descCompiled = descValue.toString();
        System.out.println("Desc compiled: " + descCompiled);
        System.out.println("Desc compiled bytes: " + descCompiled.getBytes("UTF-8").length);
        System.out.println("Desc compiled chars: " + descCompiled.length());
    }
}
