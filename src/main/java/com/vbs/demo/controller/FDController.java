package com.vbs.demo.controller;

import com.vbs.demo.dto.FDdtos.BreakRequestDto;
import com.vbs.demo.dto.FDdtos.FdActionDto;
import com.vbs.demo.dto.FDdtos.FdDto;
import com.vbs.demo.models.FixedDeposit;
import com.vbs.demo.models.Notification;
import com.vbs.demo.models.Transaction;
import com.vbs.demo.models.User;
import com.vbs.demo.repositiores.FixedDepositRepo;
import com.vbs.demo.repositiores.NotificationRepo;
import com.vbs.demo.repositiores.TransactionRepo;
import com.vbs.demo.repositiores.UserRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@CrossOrigin(origins = "*")
public class FDController {

    @Autowired
    FixedDepositRepo fixedDepositRepo;
    @Autowired
    UserRepo userRepo;
    @Autowired
    TransactionRepo transactionRepo;
    @Autowired
    NotificationRepo notificationRepo;

    private void notifyAllBanks(String message) {
        List<User> banks = userRepo.findAllByRole("bank");
        banks.forEach(b -> {
            Notification n = new Notification();
            n.setUserId(b.getId());
            n.setMessage(message);
            n.setType("INFO");
            notificationRepo.save(n);
        });
    }

    // ─────────────────────────────────────────
    // CUSTOMER - Apply for FD
    // ─────────────────────────────────────────

    @PostMapping("/fd/apply")
    public String applyFD(@RequestBody FdDto obj)
    {
        // Step 1: Find the user
        User user = userRepo.findById(obj.getUserId()).orElseThrow(() -> new RuntimeException("User not found"));

        // Step 2: Only customers can apply
        if (!user.getRole().equalsIgnoreCase("customer"))
            return "Only customers can apply for Fixed Deposit";

        // Step 3: Minimum FD amount is 1000
        if (obj.getAmount() < 1000)
            return "Minimum FD amount is 1000";

        // Step 4: Duration must be 3, 6, 12, or 24 months
        if (obj.getDurationMonths() != 3 && obj.getDurationMonths() != 6
                && obj.getDurationMonths() != 12 && obj.getDurationMonths() != 24)
            return "Valid durations are: 3, 6, 12, or 24 months";

        // Step 5: User must have enough balance (min 500 should remain)
        if (user.getBalance() - obj.getAmount() < 500)
            return "Insufficient balance. Minimum 500 must remain in account";

        // Step 6: Create FD and save it
        FixedDeposit fd = new FixedDeposit();
        fd.setUserId(user.getId());
        fd.setAmount(obj.getAmount());
        fd.setDurationMonths(obj.getDurationMonths());
        fd.setInterestRate(7.5);
        fd.setStatus("PENDING");
        fixedDepositRepo.save(fd);
        notifyAllBanks("🏦 New FD application of ₹" + obj.getAmount() + " from @" + user.getUsername());

        return "FD application submitted! Awaiting bank approval.";
    }

    // ─────────────────────────────────────────
    // CUSTOMER - View my FDs
    // ─────────────────────────────────────────

    @GetMapping("/fd/{userId}")
    public List<FixedDeposit> getMyFDs(@PathVariable int userId)
    {
        return fixedDepositRepo.findAllByUserId(userId);
    }

    // ─────────────────────────────────────────
    // CUSTOMER - Request to break FD
    // ─────────────────────────────────────────

    @PostMapping("/fd/break-request")
    public String requestBreak(@RequestBody BreakRequestDto obj)
    {
        // Step 1: Find the FD
        FixedDeposit fd = fixedDepositRepo.findById(obj.getFdId()).orElseThrow(() -> new RuntimeException("FD not found"));

        // Step 2: FD must belong to this user
        if (fd.getUserId() != obj.getUserId())
            return "This FD does not belong to you";

        // Step 3: FD must be ACTIVE to break
        if (!fd.getStatus().equals("ACTIVE"))
            return "Only ACTIVE Fixed Deposits can be broken";

        // Step 4: Change status and save
        fd.setStatus("BREAK_REQUESTED");
        fixedDepositRepo.save(fd);
        User u = userRepo.findById(obj.getUserId()).orElse(null);
        notifyAllBanks("🔓 Break request for FD #" + obj.getFdId() + " from @" + (u != null ? u.getUsername() : obj.getUserId()));

        return "Break request submitted. Awaiting bank approval.";
    }

    // ─────────────────────────────────────────
    // BANK - View all PENDING FD applications
    // ─────────────────────────────────────────

    @GetMapping("/fd/pending")
    public List<FixedDeposit> getPendingFDs()
    {
        return fixedDepositRepo.findAllByStatus("PENDING");
    }

    // ─────────────────────────────────────────
    // BANK - View all BREAK REQUESTS
    // ─────────────────────────────────────────

    @GetMapping("/fd/break-pending")
    public List<FixedDeposit> getBreakPending()
    {
        return fixedDepositRepo.findAllByStatus("BREAK_REQUESTED");
    }

    // ─────────────────────────────────────────
    // BANK - Approve FD application
    // ─────────────────────────────────────────

    @PostMapping("/fd/approve/{fdId}")
    public String approveFD(@PathVariable int fdId, @RequestBody FdActionDto obj)
    {
        // Step 1: Find the FD
        FixedDeposit fd = fixedDepositRepo.findById(fdId).orElseThrow(() -> new RuntimeException("FD not found"));

        // Step 2: FD must be in PENDING state
        if (!fd.getStatus().equals("PENDING"))
            return "FD is not in PENDING state";

        // Step 3: Find the user
        User user = userRepo.findById(fd.getUserId()).orElseThrow(() -> new RuntimeException("User not found"));

        // Step 4: Re-check balance at time of approval
        if (user.getBalance() - fd.getAmount() < 500)
            return "User has insufficient balance now. Cannot approve.";

        // Step 5: Deduct amount from user balance
        user.setBalance(user.getBalance() - fd.getAmount());
        userRepo.save(user);

        // Step 6: Activate the FD
        fd.setStatus("ACTIVE");
        fixedDepositRepo.save(fd);

        // Step 7: Save transaction
        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("FD_CREATED");
        t.setAmount(fd.getAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("Fixed Deposit of " + fd.getAmount() + " locked for " + fd.getDurationMonths() + " months");
        transactionRepo.save(t);

        return "FD approved! " + fd.getAmount() + " locked successfully.";
    }

    // ─────────────────────────────────────────
    // BANK - Reject FD application
    // ─────────────────────────────────────────

    @PostMapping("/fd/reject/{fdId}")
    public String rejectFD(@PathVariable int fdId, @RequestBody FdActionDto obj)
    {
        // Step 1: Find the FD
        FixedDeposit fd = fixedDepositRepo.findById(fdId).orElseThrow(() -> new RuntimeException("FD not found"));

        // Step 2: FD must be in PENDING state
        if (!fd.getStatus().equals("PENDING"))
            return "FD is not in PENDING state";

        // Step 3: Set status to REJECTED and save reason
        fd.setStatus("REJECTED");
        if (obj.getRejectionReason() != null)
            fd.setRejectionReason(obj.getRejectionReason());
        else
            fd.setRejectionReason("Rejected by bank");
        fixedDepositRepo.save(fd);

        return "FD rejected. Reason: " + fd.getRejectionReason();
    }

    // ─────────────────────────────────────────
    // BANK - Approve Break Request
    // (Only principal returned, NO interest)
    // ─────────────────────────────────────────

    @PostMapping("/fd/break-approve/{fdId}")
    public String approveBreak(@PathVariable int fdId, @RequestBody FdActionDto obj)
    {
        // Step 1: Find the FD
        FixedDeposit fd = fixedDepositRepo.findById(fdId).orElseThrow(() -> new RuntimeException("FD not found"));

        // Step 2: Must have a break request
        if (!fd.getStatus().equals("BREAK_REQUESTED"))
            return "No break request found for this FD";

        // Step 3: Find the user
        User user = userRepo.findById(fd.getUserId()).orElseThrow(() -> new RuntimeException("User not found"));

        // Step 4: Refund only principal amount (no interest)
        user.setBalance(user.getBalance() + fd.getAmount());
        userRepo.save(user);

        // Step 5: Mark FD as BROKEN
        fd.setStatus("BROKEN");
        fixedDepositRepo.save(fd);

        // Step 6: Save transaction
        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("FD_BROKEN");
        t.setAmount(fd.getAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("FD broken early. Only principal " + fd.getAmount() + " returned. Interest is forfeited.");
        transactionRepo.save(t);

        return "FD broken. " + fd.getAmount() + " (principal only) credited back to your account.";
    }

    // ─────────────────────────────────────────
    // BANK - Mark FD as Matured
    // (Principal + Interest both returned)
    // ─────────────────────────────────────────

    @PostMapping("/fd/mature/{fdId}")
    public String matureFD(@PathVariable int fdId, @RequestBody FdActionDto obj)
    {
        // Step 1: Find the FD
        FixedDeposit fd = fixedDepositRepo.findById(fdId).orElseThrow(() -> new RuntimeException("FD not found"));

        // Step 2: FD must be ACTIVE
        if (!fd.getStatus().equals("ACTIVE"))
            return "FD is not ACTIVE";

        // Step 3: Find the user
        User user = userRepo.findById(fd.getUserId()).orElseThrow(() -> new RuntimeException("User not found"));

        // Step 4: Credit full maturity amount (principal + interest)
        user.setBalance(user.getBalance() + fd.getMaturityAmount());
        userRepo.save(user);

        // Step 5: Mark FD as MATURED
        fd.setStatus("MATURED");
        fixedDepositRepo.save(fd);

        // Step 6: Save transaction
        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("FD_MATURED");
        t.setAmount(fd.getMaturityAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("FD matured. " + fd.getMaturityAmount() + " credited (Principal + Interest).");
        transactionRepo.save(t);

        return "FD matured! " + fd.getMaturityAmount() + " credited to " + user.getUsername() + "'s account.";
    }

    // ─────────────────────────────────────────
    // ADMIN - View all FDs
    // ─────────────────────────────────────────

    @GetMapping("/fd/all")
    public List<FixedDeposit> getAllFDs()
    {
        return fixedDepositRepo.findAll();
    }

    // ─────────────────────────────────────────
    // ADMIN - View FD Stats
    // ─────────────────────────────────────────

    @GetMapping("/fd/stats")
    public Map<String, Object> getFDStats()
    {
        List<FixedDeposit> all = fixedDepositRepo.findAll();

        // Count each type
        long activeFDs  = all.stream().filter(f -> f.getStatus().equals("ACTIVE")).count();
        long pendingFDs = all.stream().filter(f -> f.getStatus().equals("PENDING")).count();
        long brokenFDs  = all.stream().filter(f -> f.getStatus().equals("BROKEN")).count();
        long maturedFDs = all.stream().filter(f -> f.getStatus().equals("MATURED")).count();

        // Total money invested (only ACTIVE FDs)
        double totalInvested = all.stream()
                .filter(f -> f.getStatus().equals("ACTIVE"))
                .mapToDouble(FixedDeposit::getAmount).sum();

        // Total maturity value (only ACTIVE FDs)
        double totalMaturity = all.stream()
                .filter(f -> f.getStatus().equals("ACTIVE"))
                .mapToDouble(FixedDeposit::getMaturityAmount).sum();

        // Put everything in a map and return
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeFDs",  activeFDs);
        stats.put("pendingFDs", pendingFDs);
        stats.put("brokenFDs",  brokenFDs);
        stats.put("maturedFDs", maturedFDs);
        stats.put("totalInvested", totalInvested);
        stats.put("totalMaturityValue", totalMaturity);
        return stats;
    }
}