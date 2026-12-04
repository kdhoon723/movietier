//20241476-김도훈-(2026-12-05)
package com.movietier.service;

import com.movietier.dao.UserDAO;
import com.movietier.model.User;
import com.movietier.util.ApiException;

import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.util.regex.Pattern;

import org.mindrot.jbcrypt.BCrypt;

/** 회원가입·로그인(FR-01, FR-02). 입력 규칙은 요구사항 3.10 */
public class AuthService {

    private static final Pattern USERNAME = Pattern.compile("^[a-z0-9_]{4,20}$");
    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("[0-9]");

    private final UserDAO userDAO = new UserDAO();

    public User signup(String username, String password, String displayName) throws SQLException {
        username = username == null ? "" : username.trim();
        displayName = displayName == null ? "" : displayName.trim();
        validateUsername(username);
        validatePassword(password);
        if (displayName.isEmpty() || displayName.length() > 20) {
            throw new ApiException(400, "INVALID_INPUT", "닉네임은 1~20자로 입력해 주세요");
        }
        if (userDAO.findByUsername(username) != null) {
            throw duplicate();
        }
        String hash = BCrypt.hashpw(password, BCrypt.gensalt());
        try {
            int id = userDAO.insert(username, hash, displayName, false);
            return userDAO.findById(id);
        } catch (SQLIntegrityConstraintViolationException e) {
            // 중복 확인과 저장 사이에 같은 아이디가 먼저 들어온 경우
            throw duplicate();
        }
    }

    /** 아이디·비밀번호 확인. 무엇이 틀렸는지 구분하지 않는다(EX-E03). 테스트 사용자는 로그인할 수 없다 */
    public User login(String username, String password) throws SQLException {
        if (username == null || password == null || username.isBlank() || password.isEmpty()) {
            throw loginFailed();
        }
        User user = userDAO.findByUsername(username.trim());
        if (user == null || user.isDemo() || !BCrypt.checkpw(password, user.getPasswordHash())) {
            throw loginFailed();
        }
        return user;
    }

    static void validateUsername(String username) {
        if (!USERNAME.matcher(username).matches()) {
            throw new ApiException(400, "INVALID_INPUT", "아이디는 영문 소문자·숫자·밑줄 4~20자로 입력해 주세요");
        }
    }

    static void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 64
                || !HAS_LETTER.matcher(password).find() || !HAS_DIGIT.matcher(password).find()) {
            throw new ApiException(400, "INVALID_INPUT", "비밀번호는 영문과 숫자를 포함해 8~64자로 입력해 주세요");
        }
    }

    private static ApiException duplicate() {
        return new ApiException(409, "DUPLICATE_USERNAME", "이미 사용 중인 아이디예요");
    }

    private static ApiException loginFailed() {
        return new ApiException(401, "LOGIN_FAILED", "아이디 또는 비밀번호가 맞지 않아요");
    }
}
