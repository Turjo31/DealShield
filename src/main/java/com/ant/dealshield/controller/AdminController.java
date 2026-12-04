package com.ant.dealshield.controller;

import com.ant.dealshield.dto.AdminPaymentRequestResponse;
import com.ant.dealshield.dto.AdminTransactionResponse;
import com.ant.dealshield.dto.AdminUserResponse;
import com.ant.dealshield.service.AdminManagementService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminManagementService adminManagementService;

    public AdminController(AdminManagementService adminManagementService) {
        this.adminManagementService = adminManagementService;
    }

    @GetMapping("/users")
    public List<AdminUserResponse> getUsers() {
        return adminManagementService.getUsers();
    }

    @GetMapping("/payment-requests")
    public List<AdminPaymentRequestResponse> getPaymentRequests() {
        return adminManagementService.getPaymentRequests();
    }

    @GetMapping("/transactions")
    public List<AdminTransactionResponse> getTransactions() {
        return adminManagementService.getTransactions();
    }
}
