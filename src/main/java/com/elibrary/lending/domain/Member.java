package com.elibrary.lending.domain;

import lombok.Getter;

import java.util.Objects;

/** 借阅规则需要的会员身份与状态。 */
@Getter
public final class Member {
    private final long id;
    private final MemberStatus status;

    public Member(long id, MemberStatus status) {
        if (id <= 0) {
            throw new IllegalArgumentException("member id must be positive");
        }
        this.id = id;
        this.status = Objects.requireNonNull(status, "status");
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }
}
