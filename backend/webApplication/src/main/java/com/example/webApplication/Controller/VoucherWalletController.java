package com.example.webApplication.Controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.webApplication.Dto.VoucherCardResponse;
import com.example.webApplication.Service.VoucherWalletService;

@RestController
@RequestMapping("/api/vouchers")
@PreAuthorize("hasRole('CUSTOMER')")
public class VoucherWalletController {

    private final VoucherWalletService walletService;

    public VoucherWalletController(VoucherWalletService walletService) {
        this.walletService = walletService;
    }

    @GetMapping("/available")
    public List<VoucherCardResponse> available(Authentication authentication) {
        return walletService.available(authentication.getName());
    }

    @GetMapping("/mine")
    public List<VoucherCardResponse> mine(Authentication authentication) {
        return walletService.mine(authentication.getName());
    }

    @PostMapping("/{id}/claim")
    @ResponseStatus(HttpStatus.CREATED)
    public VoucherCardResponse claim(Authentication authentication, @PathVariable long id) {
        return walletService.claim(authentication.getName(), id);
    }
}
