//20241476-김도훈-(2026-12-05)
package com.movietier.model;

/** 이름과 개수(관리자 통계 표). JSP EL이 읽도록 getter를 둔다 */
public class NameCount {
    private final String name;
    private final int count;

    public NameCount(String name, int count) {
        this.name = name;
        this.count = count;
    }

    public String getName() {
        return name;
    }

    public int getCount() {
        return count;
    }
}
