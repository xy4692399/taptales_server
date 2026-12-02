import java.io.*;
public class PrintBody3 {
    public static void main(String[] args) throws Exception {
        byte[] src = new byte[2000];
        try (FileInputStream fis = new FileInputStream("D:/codex/taptales/custom/back/src/main/java/com/taptales/service/WxPayService.java")) {
            fis.read(src);
        }
        int idx = new String(src, "UTF-8").indexOf("description");
        // Print hex around description
        for (int i = idx; i < idx + 60 && i < src.length; i++) {
            System.out.printf("%02x ", src[i]);
        }
        System.out.println();
        // Now build the body exactly as Java would
        String appId = "wx46b9c40eef053412";
        String mchId = "1001453655";
        String orderNo = "TT2026110210153000001";
        String notifyUrl = "https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify";
        String openid = "0b1JNR100qGDLX1pLS2000x0Ho4JNR1t";
        int amountCents = 10;
        String body = "{\"appid\":\"" + appId + "\",\"mchid\":\"" + mchId + "\",\"description\":\"TapTales\\u56e2\\u8d2d\\u6d3b\\u52a8\",\"out_trade_no\":\"" + orderNo + "\",\"notify_url\":\"" + notifyUrl + "\",\"amount\":{\"total\":" + amountCents + ",\"currency\":\"CNY\"},\"payer\":{\"openid\":\"" + openid + "\"}}";
        System.out.println("Body bytes: " + body.getBytes("UTF-8").length);
        System.out.println("Body: " + body);
    }
}
