package com.group9.campusqa.util;

import com.group9.campusqa.common.ResultCode;
import com.group9.campusqa.exception.BizException;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** 将旧版 Word DOC 提取为上传目录内的受控临时 TXT。 */
@Component
public class DocConversionUtil {

    @Value("${campus-qa.upload.dir:../storage/uploads}")
    private String uploadDir;

    public Path convertToTemporaryTxt(String docPath) {
        Path root = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path source = Paths.get(docPath).toAbsolutePath().normalize();
        if (!source.startsWith(root)) {
            throw new BizException(ResultCode.BAD_REQUEST, "DOC文件不在受控上传目录内");
        }
        try {
            Files.createDirectories(root);
            String text;
            try (FileInputStream input = new FileInputStream(source.toFile());
                 WordExtractor extractor = new WordExtractor(input)) {
                text = extractor.getText();
            }
            if (text == null || text.trim().isEmpty()) {
                throw new BizException(ResultCode.BAD_REQUEST, "DOC文档未提取到有效文本");
            }
            Path temp = Files.createTempFile(root, "doc-converted-", ".txt");
            Files.writeString(temp, text, StandardCharsets.UTF_8);
            return temp;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ResultCode.BAD_REQUEST, "DOC文档转换失败: " + e.getMessage());
        }
    }

    public void cleanup(Path path) {
        if (path == null) return;
        try {
            Files.deleteIfExists(path);
        } catch (Exception ignored) {
            // 临时文件清理由定期任务兜底，不影响文档最终状态。
        }
    }
}
