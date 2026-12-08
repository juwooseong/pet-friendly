package com.petspot.infrastructure.publicdata.kcisa;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 문화정보원 CSV(UTF-8, BOM 있음)를 읽어 행마다 "컬럼명 → 값" 맵으로 돌려준다 (TSK-DATA-016).
 *
 * <p>RFC 4180 형식(쌍따옴표로 감싼 값 안의 쉼표·줄바꿈, {@code ""} 이스케이프)을 처리한다. 의존성을 늘리지 않으려고 직접 구현했다.
 */
public final class KcisaCsvReader {

    private KcisaCsvReader() {
    }

    public static List<Map<String, String>> read(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return read(reader);
        }
    }

    public static List<Map<String, String>> read(Reader reader) throws IOException {
        List<List<String>> records = parse(reader);
        List<Map<String, String>> rows = new ArrayList<>();
        if (records.isEmpty()) {
            return rows;
        }
        List<String> header = records.get(0).stream().map(h -> h.replace("﻿", "").trim()).toList();
        for (int i = 1; i < records.size(); i++) {
            List<String> values = records.get(i);
            if (values.size() == 1 && values.get(0).isBlank()) {
                continue; // 빈 줄
            }
            Map<String, String> row = new LinkedHashMap<>();
            for (int c = 0; c < header.size(); c++) {
                row.put(header.get(c), c < values.size() ? values.get(c).trim() : "");
            }
            rows.add(row);
        }
        return rows;
    }

    private static List<List<String>> parse(Reader source) throws IOException {
        Reader reader = source.markSupported() ? source : new java.io.BufferedReader(source);
        List<List<String>> records = new ArrayList<>();
        List<String> current = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean any = false;
        int ch;
        while ((ch = reader.read()) != -1) {
            any = true;
            char c = (char) ch;
            if (inQuotes) {
                if (c == '"') {
                    reader.mark(1);
                    int next = reader.read();
                    if (next == '"') {
                        field.append('"');
                    } else {
                        inQuotes = false;
                        if (next == -1) {
                            break;
                        }
                        reader.reset();
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                current.add(field.toString());
                field.setLength(0);
            } else if (c == '\n') {
                current.add(field.toString());
                field.setLength(0);
                records.add(current);
                current = new ArrayList<>();
            } else if (c != '\r') {
                field.append(c);
            }
        }
        if (any && (field.length() > 0 || !current.isEmpty())) {
            current.add(field.toString());
            records.add(current);
        }
        return records;
    }
}
