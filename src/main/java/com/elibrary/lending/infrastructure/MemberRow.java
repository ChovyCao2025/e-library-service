package com.elibrary.lending.infrastructure;

import com.elibrary.lending.domain.Member;
import com.elibrary.lending.domain.MemberStatus;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 会员持久化查询模型。 */
@Getter
@Setter
@NoArgsConstructor
public class MemberRow {
    private long memberId;
    private String name;
    private MemberStatus status;

    public Member toDomain() {
        return new Member(memberId, status);
    }
}
