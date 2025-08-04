package com.techstar.ai.iqs.sql;

import com.techstar.ai.iqs.sql.entity.AnalyTable;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.List;


public class TestAnalyzeSqlLineage {
    public static void init() {
        try {
            String filePath = "D:/work/血缘分析/test.sql";
            StringBuilder sqlBuilder = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sqlBuilder.append(line).append("\n");
                }
            } catch (IOException e) {
                System.err.println("读取文件时出错: " + e.getMessage());
                return;
            }
            String sql = sqlBuilder.toString().trim();
            AnalyzeSqlLineage resolver = new AnalyzeSqlLineage(sql);
            List<AnalyTable> physicalTables = resolver.getPhysicalTables();
            System.out.println(physicalTables);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    public static void main(String[] args) {
        init();
    }
}
