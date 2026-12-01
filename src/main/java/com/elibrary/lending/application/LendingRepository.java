package com.elibrary.lending.application;

import com.elibrary.lending.domain.LendingCapacityType;
import com.elibrary.lending.domain.Loan;
import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.lending.domain.Member;

import java.time.LocalDateTime;
import java.util.List;

/** Lending 应用层所需的权威数据持久化端口。 */
public interface LendingRepository {
    int insertRequest(long requestId, long userId, String idemKey, long bookId, LocalDateTime now);

    Loan findLoanByIdempotencyKey(long userId, String idemKey);

    Member lockMember(long memberId);

    int initializeCapacity(long bookId, LendingCapacityType type, Integer licensedSeats,
                           LocalDateTime now);

    CapacityState lockCapacity(long bookId);

    int updateLicensedSeats(long bookId, int licensedSeats, LocalDateTime now);

    long countActiveByMember(long memberId, LocalDateTime now);

    long countActiveByBook(long bookId, LocalDateTime now);

    boolean existsActive(long memberId, long bookId, LocalDateTime now);

    List<Loan> findOverdueByMemberForUpdate(long memberId, LocalDateTime now);

    int insertLoan(Loan loan);

    Loan findLoan(long loanId, long userId);

    Loan lockLoan(long loanId, long userId);

    Loan lockLoanById(long loanId);

    int closeLoan(Loan loan, LocalDateTime now);

    List<Loan> listLoans(long userId, LoanStatus status, LocalDateTime now,
                         Long afterLoanId, int limit);
}
