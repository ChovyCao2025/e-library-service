package com.elibrary.lending.infrastructure;

import com.elibrary.lending.application.CapacityState;
import com.elibrary.lending.application.LendingRepository;
import com.elibrary.lending.domain.LendingCapacityType;
import com.elibrary.lending.domain.LendingFailure;
import com.elibrary.lending.domain.LendingRuleViolation;
import com.elibrary.lending.domain.Loan;
import com.elibrary.lending.domain.LoanStatus;
import com.elibrary.lending.domain.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/** 以 MyBatis Row 映射实现 Lending 持久化端口。 */
@Repository
@RequiredArgsConstructor
public class MyBatisLendingRepository implements LendingRepository {
    private final LendingMapper mapper;

    @Override
    public int insertRequest(long requestId, long userId, String idemKey, long bookId,
                             LocalDateTime now) {
        return mapper.insertRequest(requestId, userId, idemKey, bookId, now);
    }

    @Override
    public Loan findLoanByIdempotencyKey(long userId, String idemKey) {
        return toDomain(mapper.findLoanByIdempotencyKey(userId, idemKey));
    }

    @Override
    public Member lockMember(long memberId) {
        MemberRow row = mapper.lockMember(memberId);
        return row == null ? null : row.toDomain();
    }

    @Override
    public int initializeCapacity(long bookId, LendingCapacityType type, Integer licensedSeats,
                                  LocalDateTime now) {
        return mapper.initializeCapacity(bookId, type, licensedSeats, now);
    }

    @Override
    public CapacityState lockCapacity(long bookId) {
        LendingCapacityRow row = mapper.lockCapacity(bookId);
        return row == null ? null : new CapacityState(
                row.getBookId(), row.toDomain(), row.getVersion());
    }

    @Override
    public int updateLicensedSeats(long bookId, int licensedSeats, LocalDateTime now) {
        return mapper.updateLicensedSeats(bookId, licensedSeats, now);
    }

    @Override
    public long countActiveByMember(long memberId, LocalDateTime now) {
        return mapper.countActiveByMember(memberId, now);
    }

    @Override
    public long countActiveByBook(long bookId, LocalDateTime now) {
        return mapper.countActiveByBook(bookId, now);
    }

    @Override
    public boolean existsActive(long memberId, long bookId, LocalDateTime now) {
        return mapper.existsActive(memberId, bookId, now);
    }

    @Override
    public List<Loan> findOverdueByMemberForUpdate(long memberId, LocalDateTime now) {
        return mapper.findOverdueByMemberForUpdate(memberId, now).stream()
                .map(LoanRow::toDomain).toList();
    }

    @Override
    public int insertLoan(Loan loan) {
        try {
            return mapper.insertLoan(LoanRow.fromDomain(loan));
        } catch (DuplicateKeyException exception) {
            throw new LendingRuleViolation(LendingFailure.ALREADY_BORROWED);
        }
    }

    @Override
    public Loan findLoan(long loanId, long userId) {
        return toDomain(mapper.findLoan(loanId, userId));
    }

    @Override
    public Loan lockLoan(long loanId, long userId) {
        return toDomain(mapper.lockLoan(loanId, userId));
    }

    @Override
    public Loan lockLoanById(long loanId) {
        return toDomain(mapper.lockLoanById(loanId));
    }

    @Override
    public int closeLoan(Loan loan, LocalDateTime now) {
        return mapper.closeLoan(LoanRow.fromDomain(loan), now);
    }

    @Override
    public List<Loan> listLoans(long userId, LoanStatus status, LocalDateTime now,
                                Long afterLoanId, int limit) {
        return mapper.listLoans(userId, status, now, afterLoanId, limit).stream()
                .map(LoanRow::toDomain).toList();
    }

    private static Loan toDomain(LoanRow row) {
        return row == null ? null : row.toDomain();
    }
}
