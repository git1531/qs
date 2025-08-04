package com.techstar.ai.iqs.chat;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public class ResourceFileUtils {
    /**
     * @param filename  资源文件名（位于 resources 根目录）
     */
    public static String renderTemplate(String filename) throws IOException {
        return readResourceFile(filename);
    }

    private static String readResourceFile(String filename) throws IOException {
        try (InputStream is = new FileInputStream(filename) {
        }) {
            if (is == null) throw new IOException("文件不存在: " + filename);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
