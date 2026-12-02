package com.ant.dealshield.service;

import com.ant.dealshield.dto.TransactionResponse;

public record TransactionCreationResult(TransactionResponse transaction, boolean created) {
}
