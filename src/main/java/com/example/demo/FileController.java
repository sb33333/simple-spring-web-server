package com.example.demo;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

import java.io.File;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

@Controller
public class FileController {

    @Value("${resource.path:./resource}")
    private String rootPath;

    @GetMapping("/**")
    public Object handleRequest(HttpServletRequest request) throws IOException {
        File baseDir = new File(rootPath).getCanonicalFile();
        String baseDirPath = baseDir.getAbsolutePath();

        // [핵심 개선] URI의 인코딩된 공백(%20 등)을 실제 문자로 디코딩합니다.
        String requestUri = request.getRequestURI();
        String decodedPath = URLDecoder.decode(requestUri, StandardCharsets.UTF_8);

        // 디코딩된 경로로 파일 객체 생성
        File target = new File(baseDir, decodedPath).getCanonicalFile();

        // 예외 상황 처리 
        // 보안 체크
        if (!target.getAbsolutePath().startsWith(baseDirPath)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Access Denied.");
        }
        if (!target.exists()) {
            return ResponseEntity.notFound().build();
        }

        if (target.isDirectory()) {
            return renderDirectoryListing(decodedPath, target);
        }

        // String contentType = Files.probeContentType(target.toPath());
        String contentType = MediaTypeFactory.getMediaType(target.getName()).map(MediaType::toString).orElse(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .body(new FileSystemResource(target));
    }

    private ResponseEntity<String> renderDirectoryListing(String requestPath, File directory) {
        // 경로 끝에 슬래시가 없으면 붙여줌 (상대 경로 링크 계산용)
        String normalizedPath = requestPath.endsWith("/") ? requestPath : requestPath + "/";
        File[] files = directory.listFiles();

        StringBuilder html = new StringBuilder();
        html.append("<html><head><meta charset='utf-8'></head><body>");
        html.append("<h2>Index of ").append(requestPath).append("</h2><hr><ul>");

        if (!requestPath.equals("/")) {
            html.append("<li><a href='../'>.. (Parent)</a></li>");
        }

        if (files != null) {
            Arrays.sort(files);
            for (File f : files) {
                String name = f.getName() + (f.isDirectory() ? "/" : "");
                // HTML 내 링크도 공백이 있을 수 있으므로 브라우저가 알아서 처리하도록 이름 그대로 넣어줍니다.
                html.append(String.format("<li><a href='%s%s'>%s</a></li>",
                        normalizedPath, f.getName(), name));
            }
        }
        html.append("</ul></body></html>");

        return ResponseEntity.ok().contentType(MediaType.TEXT_HTML).body(html.toString());
    }
}