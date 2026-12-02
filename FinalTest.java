import java.io.*;
import java.security.*;
import java.security.spec.*;
import java.util.*;
public class FinalTest {
    public static void main(String[] args) throws Exception {
        byte[] keyBytes = new byte[0];
        try (BufferedReader br = new BufferedReader(new FileReader("D:/codex/taptales/custom/back/cert/apiclient_key.pem"))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                if (!line.startsWith("-----")) sb.append(line.trim());
            }
            keyBytes = Base64.getDecoder().decode(sb.toString());
        }
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        PrivateKey privKey = KeyFactory.getInstance("RSA").generatePrivate(spec);
        String desc = "TapTales\\u56e2\\u8d2d\\u6d3b\\u52a8";
        String body = "{\"appid\":\"wx46b9c40eef053412\",\"mchid\":\"1001453655\",\"description\":\"" + desc + "\",\"out_trade_no\":\"TT2026110210153000001\",\"notify_url\":\"https://twiddling-stiffly-quaking.ngrok-free.dev/api/pay/notify\",\"amount\":{\"total\":10,\"currency\":\"CNY\"},\"payer\":{\"openid\":\"0b1JNR100qGDLX1pLS2000x0Ho4JNR1t\"}}";
        System.out.println("body.length(): " + body.length());
        System.out.println("body bytes: " + body.getBytes("UTF-8").length);
        String signStr = "POST\nhttps://api.mch.weixin.qq.com/v3/pay/transactions/jsapi\n1793586114\nZIN6aZyPL03Juh60VzGDE5LfTcxCcF1\n" + body + "\n";
        System.out.println("signStr.length(): " + signStr.length());
        System.out.println("signStr bytes: " + signStr.getBytes("UTF-8").length);
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privKey);
        sig.update(signStr.getBytes("UTF-8"));
        System.out.println("Sig: " + Base64.getEncoder().encodeToString(sig.sign()));
    }
}
