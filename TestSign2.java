import java.io.*;
public class TestSign2 {
    public static void main(String[] args) throws Exception {
        // Read the ACTUAL source bytes from WxPayService.java
        byte[] src = new byte[5000];
        try (FileInputStream fis = new FileInputStream("D:/codex/taptales/custom/back/src/main/java/com/taptales/service/WxPayService.java")) {
            fis.read(src);
        }
        int descIdx = new String(src, "UTF-8").indexOf("description");
        // Extract the exact desc fragment from source
        int tapIdx = descIdx + "description\\\":\\\"".getBytes("UTF-8").length;
        // Find the end of the desc value (before \\"\")
        int endIdx = tapIdx;
        while (endIdx < src.length && src[endIdx] != '"') endIdx++;
        // The desc value source bytes (between the quotes)
        byte[] descSrc = java.util.Arrays.copyOfRange(src, tapIdx, endIdx);
        System.out.println("Desc source bytes (" + descSrc.length + "):");
        for (int i = 0; i < descSrc.length; i++) {
            System.out.printf("%02x ", descSrc[i]);
        }
        System.out.println();
        
        // Now simulate Java string compilation precisely
        // Process the source bytes as Java would
        byte[] descValue = new byte[descSrc.length * 2]; // worst case: all escapes
        int vPos = 0;
        for (int i = 0; i < descSrc.length; i++) {
            if (descSrc[i] == (byte)0x5C) { // backslash
                if (i + 1 < descSrc.length && descSrc[i+1] == (byte)0x5C) {
                    // \\ -> literal backslash
                    descValue[vPos++] = (byte)0x5C;
                    i++;
                } else if (i + 5 < descSrc.length && descSrc[i+1] == (byte)0x75) {
                    // \uXXXX -> unicode char
                    int cp = Integer.parseInt(new String(descSrc, i+2, 4), 16);
                    char c = (char) cp;
                    if (cp <= 0xFFFF) {
                        byte[] cb = String.valueOf(c).getBytes("UTF-8");
                        System.arraycopy(cb, 0, descValue, vPos, cb.length);
                        vPos += cb.length;
                    }
                    i += 5;
                } else {
                    descValue[vPos++] = descSrc[i];
                }
            } else {
                descValue[vPos++] = descSrc[i];
            }
        }
        byte[] descResult = java.util.Arrays.copyOf(descValue, vPos);
        System.out.println("Desc value chars: " + new String(descResult, "UTF-8"));
        System.out.println("Desc value bytes: " + descResult.length);
        System.out.println("Desc value hex: " + bytesToHex(descResult));
    }
    static String bytesToHex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
