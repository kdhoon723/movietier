//20241476-김도훈-(2026-12-05)
package com.movietier.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * DB 연결. 수업 예제의 DBUtil과 같은 역할이고, 접속 정보는 코드에 쓰지 않고 AppConfig에서 읽는다.
 */
public final class DBUtil {

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    private DBUtil() {
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(
            AppConfig.require(AppConfig.DB_URL),
            AppConfig.require(AppConfig.DB_USER),
            AppConfig.get(AppConfig.DB_PASSWORD));
    }
}
