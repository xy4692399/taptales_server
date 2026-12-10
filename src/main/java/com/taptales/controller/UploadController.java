package com.taptales.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.taptales.util.Result;

import javax.servlet.http.HttpServletRequest;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/upload")
public class UploadController {
    @Value("${file.upload-path}")
    private String uploadPath;
    @Value("${file.public-base-url:}")
    private String publicBaseUrl;

    @PostMapping
    public Result upload(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        if (file == null || file.isEmpty()) {
            log.warn("[upload] 文件为空，跳过");
            return Result.fail("no file");
        }
        try {
            // 记录原始文件名和大小，便于排查问题
            log.info("[upload] 开始上传 | originalFilename={} size={} bytes",
                    file.getOriginalFilename(), file.getSize());

            File dir = new File(uploadPath);
            if (!dir.exists()) {
                boolean created = dir.mkdirs();
                log.info("[upload] 创建目录 {} -> {}", uploadPath, created ? "成功" : "失败，目录可能已存在或权限不足");
            } else {
                log.info("[upload] 目标目录已存在 | path={} exists={}", uploadPath, dir.exists());
            }

            String ext = getFileExtension(file.getOriginalFilename());
            String filename = UUID.randomUUID().toString() + ext;
            File dest = new File(dir, filename);

            file.transferTo(dest);

            // 写盘后校验：文件真的在磁盘上吗、多大
            log.info("[upload] 写入完成 | filePath={} exists={} length={}",
                    dest.getAbsolutePath(), dest.exists(), dest.length());

            // 构建返回给前端的 URL
            String baseUrl;
            if (publicBaseUrl != null && !publicBaseUrl.isEmpty()) {
                baseUrl = publicBaseUrl;
            } else {
                // 反向代理（nginx 终止 TLS）下 request.getScheme() 是 http、getServerPort() 是 80，
                // 拼出的 http 链接会被小程序体验版/正式版拦截，因此一律强制 https，域名从 Host 头取
                String host = request.getHeader("Host");
                if (host == null || host.isEmpty()) {
                    host = request.getServerName();
                }
                host = host.replaceFirst(":80$", "").replaceFirst(":443$", "");
                baseUrl = "https://" + host;
            }
            if (baseUrl.contains("localhost") || baseUrl.contains("127.0.0.1")) {
                String referer = request.getHeader("Referer");
                String origin = request.getHeader("Origin");
                String hostHeader = request.getHeader("Host");
                String publicHost = (origin != null && !origin.isEmpty()) ? origin
                        : (referer != null && !referer.isEmpty()) ? referer : hostHeader;
                if (publicHost != null && !publicHost.isEmpty()) {
                    publicHost = publicHost.replaceFirst("^https?://", "");
                    baseUrl = "https://" + publicHost;
                } else {
                    baseUrl = "https://tales.fgy777.xyz";
                }
            }
            // 兜底：再次确保是 https（体验版/正式版禁止 http 图片）
            if (baseUrl.startsWith("http://")) {
                baseUrl = "https://" + baseUrl.substring("http://".length());
            }
            String url = baseUrl + "/uploads/" + filename;
            log.info("[upload] 成功 | url={} publicBase={} serverPort={}", url, publicBaseUrl, request.getServerPort());

            Map<String, Object> data = new HashMap<>();
            data.put("url", url);
            data.put("filename", filename);
            return Result.ok(data);
        } catch (IOException e) {
            log.error("[upload] 写入失败 | uploadPath={} msg={}", uploadPath, e.getMessage(), e);
            return Result.fail("upload failed: " + e.getMessage());
        }
    }

    private String getFileExtension(String filename) {
        if (filename == null || !filename.contains(".")) return ".jpg";
        return filename.substring(filename.lastIndexOf("."));
    }
}