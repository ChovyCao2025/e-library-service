package com.elibrary.lending.infrastructure;

import com.elibrary.lending.domain.LendingCapacityType;
import com.elibrary.lending.domain.LoanStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/** 借阅持久层契约；所有 SQL 集中维护于 MyBatis XML。 */
@Mapper
public interface LendingMapper {
    MemberRow lockMember(@Param("memberId") long memberId);

    int insertRequest(@Param("requestId") long requestId, @Param("userId") long userId,
                      @Param("idemKey") String idemKey, @Param("bookId") long bookId,
                      @Param("now") LocalDateTime now);

    LoanRow findLoanByIdempotencyKey(@Param("userId") long userId,
                                     @Param("idemKey") String idemKey);

    int initializeCapacity(@Param("bookId") long bookId,
                           @Param("capacityType") LendingCapacityType capacityType,
                           @Param("licensedSeats") Integer licensedSeats,
                           @Param("now") LocalDateTime now);

    LendingCapacityRow lockCapacity(@Param("bookId") long bookId);

    LendingCapacityRow findCapacity(@Param("bookId") long bookId,
                                    @Param("now") LocalDateTime now);

    List<LendingCapacityRow> findCapacities(@Param("bookIds") List<Long> bookIds,
                                            @Param("now") LocalDateTime now);

    int updateLicensedSeats(@Param("bookId") long bookId,
                            @Param("licensedSeats") int licensedSeats,
                            @Param("now") LocalDateTime now);

    long countActiveByMember(@Param("memberId") long memberId,
                             @Param("now") LocalDateTime now);

    long countActiveByBook(@Param("bookId") long bookId,
                           @Param("now") LocalDateTime now);

    boolean existsActive(@Param("memberId") long memberId, @Param("bookId") long bookId,
                         @Param("now") LocalDateTime now);

    List<LoanRow> findOverdueByMemberForUpdate(@Param("memberId") long memberId,
                                                @Param("now") LocalDateTime now);

    int insertLoan(LoanRow loan);

    LoanRow findLoan(@Param("loanId") long loanId, @Param("userId") long userId);

    LoanRow lockLoan(@Param("loanId") long loanId, @Param("userId") long userId);

    LoanRow lockLoanById(@Param("loanId") long loanId);

    int closeLoan(@Param("loan") LoanRow loan, @Param("now") LocalDateTime now);

    List<LoanRow> listLoans(@Param("userId") long userId, @Param("status") LoanStatus status,
                            @Param("now") LocalDateTime now,
                            @Param("afterLoanId") Long afterLoanId,
                            @Param("limit") int limit);

    List<LoanRow> findExpired(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
