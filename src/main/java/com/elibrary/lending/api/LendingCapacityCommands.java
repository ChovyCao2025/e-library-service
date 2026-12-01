package com.elibrary.lending.api;

/** 书目管理流程可调用的授权容量命令契约。 */
public interface LendingCapacityCommands {
    void initialize(long bookId, DigitalContentType contentType);

    void changeLicensedSeats(long bookId, int licensedSeats);
}
