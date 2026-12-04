//20241476-김도훈-(2026-12-05)
package com.movietier.controller;

import com.movietier.util.DBUtil;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

/** 서버와 DB 연결 상태 확인: GET /api/health */
@WebServlet("/api/health")
public class HealthServlet extends ApiServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "ok");
        int status = 200;
        try (Connection conn = DBUtil.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT 1")) {
            rs.next();
            body.put("db", "ok");
        } catch (Exception e) {
            log("DB 연결 확인 실패", e);
            body.put("status", "error");
            body.put("db", "error");
            status = 500;
        }
        writeJson(response, status, body);
    }
}
