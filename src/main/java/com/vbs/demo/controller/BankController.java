package com.vbs.demo.controller;

import com.vbs.demo.dto.FDdtos.FdActionDto;
import com.vbs.demo.dto.GoldDtos.GoldActionDto;
import com.vbs.demo.models.*;
import com.vbs.demo.repositiores.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(origins = "*")
public class BankController {

    @Autowired UserRepo userRepo;
    @Autowired FixedDepositRepo fixedDepositRepo;
    @Autowired GoldRepo goldRepo;
    @Autowired TransactionRepo transactionRepo;
    @Autowired NotificationRepo notificationRepo;


    private String verifyBank(int bankId) {
        User bank = userRepo.findById(bankId).orElse(null);
        if (bank == null) return "Bank user not found";
        if (!bank.getRole().equalsIgnoreCase("bank")) return "Unauthorized — not a bank user";
        return null; // null means OK
    }

    private void notify(int userId, String message) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setMessage(message);
        n.setType("INFO");
        notificationRepo.save(n);
    }



    @GetMapping("/bank/fd/pending/{bankId}")
    public Object getPendingFDs(@PathVariable int bankId)
    {
        String err = verifyBank(bankId);
        if (err != null) return err;
        return fixedDepositRepo.findAllByStatus("PENDING");
    }



    @GetMapping("/bank/fd/break-pending/{bankId}")
    public Object getBreakPending(@PathVariable int bankId)
    {
        String err = verifyBank(bankId);
        if (err != null) return err;
        return fixedDepositRepo.findAllByStatus("BREAK_REQUESTED");
    }



    @PostMapping("/bank/fd/approve/{fdId}/{bankId}")
    public String approveFD(@PathVariable int fdId, @PathVariable int bankId)
    {

        String err = verifyBank(bankId);
        if (err != null) return err;


        FixedDeposit fd = fixedDepositRepo.findById(fdId)
                .orElseThrow(() -> new RuntimeException("FD not found"));


        if (!fd.getStatus().equals("PENDING"))
            return "FD is not in PENDING state";


        User user = userRepo.findById(fd.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));


        if (user.getBalance() - fd.getAmount() < 500)
            return "User has insufficient balance. Cannot approve.";


        user.setBalance(user.getBalance() - fd.getAmount());
        userRepo.save(user);


        fd.setStatus("ACTIVE");
        fixedDepositRepo.save(fd);


        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("FD_CREATED");
        t.setAmount(fd.getAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("Fixed Deposit of " + fd.getAmount() + " locked for " + fd.getDurationMonths() + " months");
        transactionRepo.save(t);

        notify(user.getId(), "✅ Your FD of ₹" + fd.getAmount() + " has been approved and is now ACTIVE!");

        return "FD #" + fdId + " approved! ₹" + fd.getAmount() + " locked successfully.";
    }



    @PostMapping("/bank/fd/reject/{fdId}/{bankId}")
    public String rejectFD(@PathVariable int fdId, @PathVariable int bankId,
                           @RequestBody FdActionDto obj)
    {

        String err = verifyBank(bankId);
        if (err != null) return err;


        FixedDeposit fd = fixedDepositRepo.findById(fdId)
                .orElseThrow(() -> new RuntimeException("FD not found"));


        if (!fd.getStatus().equals("PENDING"))
            return "FD is not in PENDING state";

        fd.setStatus("REJECTED");
        fd.setRejectionReason(obj.getRejectionReason() != null
                ? obj.getRejectionReason() : "Rejected by bank");
        fixedDepositRepo.save(fd);
        // Notify customer
        User user = userRepo.findById(fd.getUserId()).orElse(null);
        if (user != null) notify(user.getId(), "❌ Your FD application was rejected. Reason: " + fd.getRejectionReason());

        return "FD #" + fdId + " rejected. Reason: " + fd.getRejectionReason();
    }


    @PostMapping("/bank/fd/break-approve/{fdId}/{bankId}")
    public String approveBreak(@PathVariable int fdId, @PathVariable int bankId)
    {

        String err = verifyBank(bankId);
        if (err != null) return err;


        FixedDeposit fd = fixedDepositRepo.findById(fdId)
                .orElseThrow(() -> new RuntimeException("FD not found"));


        if (!fd.getStatus().equals("BREAK_REQUESTED"))
            return "No break request found for this FD";


        User user = userRepo.findById(fd.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));


        user.setBalance(user.getBalance() + fd.getAmount());
        userRepo.save(user);


        fd.setStatus("BROKEN");
        fixedDepositRepo.save(fd);


        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("FD_BROKEN");
        t.setAmount(fd.getAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("FD broken early. Principal " + fd.getAmount() + " returned. Interest forfeited.");
        transactionRepo.save(t);

        notify(user.getId(), "✅ Your FD break request approved. ₹" + fd.getAmount() + " (principal) credited back!");

        return "FD broken. ₹" + fd.getAmount() + " (principal only) credited back.";
    }



    @PostMapping("/bank/fd/mature/{fdId}/{bankId}")
    public String matureFD(@PathVariable int fdId, @PathVariable int bankId)
    {

        String err = verifyBank(bankId);
        if (err != null) return err;


        FixedDeposit fd = fixedDepositRepo.findById(fdId)
                .orElseThrow(() -> new RuntimeException("FD not found"));


        if (!fd.getStatus().equals("ACTIVE"))
            return "FD is not ACTIVE";


        User user = userRepo.findById(fd.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));


        user.setBalance(user.getBalance() + fd.getMaturityAmount());
        userRepo.save(user);

        // Step 6: Mark as MATURED
        fd.setStatus("MATURED");
        fixedDepositRepo.save(fd);

        // Step 7: Save transaction
        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("FD_MATURED");
        t.setAmount(fd.getMaturityAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("FD matured. " + fd.getMaturityAmount() + " credited (Principal + Interest).");
        transactionRepo.save(t);
        notify(user.getId(), "✅ Your FD of ₹" + fd.getAmount() + " has matured! ₹" + fd.getMaturityAmount() + " credited!");

        return "FD matured! ₹" + fd.getMaturityAmount() + " credited to " + user.getUsername() + "'s account.";
    }

    // ═════════════════════════════════════════
    // GOLD ENDPOINTS
    // ═════════════════════════════════════════

    // ─────────────────────────────────────────
    // BANK - View all pending gold applications
    // ─────────────────────────────────────────

    @GetMapping("/bank/gold/pending/{bankId}")
    public Object getPendingGold(@PathVariable int bankId)
    {
        String err = verifyBank(bankId);
        if (err != null) return err;
        return goldRepo.findAllByStatus("PENDING");
    }

    // ─────────────────────────────────────────
    // BANK - View all gold redeem requests
    // ─────────────────────────────────────────

    @GetMapping("/bank/gold/redeem-pending/{bankId}")
    public Object getRedeemPending(@PathVariable int bankId)
    {
        String err = verifyBank(bankId);
        if (err != null) return err;
        return goldRepo.findAllByStatus("REDEEM_REQUESTED");
    }

    // ─────────────────────────────────────────
    // BANK - Approve gold buy
    // ─────────────────────────────────────────

    @PostMapping("/bank/gold/approve/{goldId}/{bankId}")
    public String approveGold(@PathVariable int goldId, @PathVariable int bankId)
    {
        // Step 1: Verify bank
        String err = verifyBank(bankId);
        if (err != null) return err;

        // Step 2: Find gold holding
        GoldSovereign gold = goldRepo.findById(goldId)
                .orElseThrow(() -> new RuntimeException("Gold holding not found"));

        // Step 3: Must be PENDING
        if (!gold.getStatus().equals("PENDING"))
            return "Gold request is not in PENDING state";

        // Step 4: Find user
        User user = userRepo.findById(gold.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Step 5: Re-check balance
        if (user.getBalance() - gold.getTotalAmount() < 500)
            return "User has insufficient balance. Cannot approve.";

        // Step 6: Deduct balance
        user.setBalance(user.getBalance() - gold.getTotalAmount());
        userRepo.save(user);

        // Step 7: Activate gold holding
        gold.setStatus("ACTIVE");
        goldRepo.save(gold);

        // Step 8: Save transaction
        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("GOLD_BUY");
        t.setAmount(gold.getTotalAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("Gold purchase of " + gold.getGrams() + "g approved at Rs" + gold.getPricePerGram() + "/g");
        transactionRepo.save(t);
        // Notify customer
        notify(user.getId(), "✅ Your gold purchase of " + gold.getGrams() + "g approved and added to holdings!");

        return "Gold approved! " + gold.getGrams() + "g added to " + user.getUsername() + "'s holdings.";
    }

    // ─────────────────────────────────────────
    // BANK - Reject gold buy
    // ─────────────────────────────────────────

    @PostMapping("/bank/gold/reject/{goldId}/{bankId}")
    public String rejectGold(@PathVariable int goldId, @PathVariable int bankId,
                             @RequestBody GoldActionDto obj)
    {
        // Step 1: Verify bank
        String err = verifyBank(bankId);
        if (err != null) return err;

        // Step 2: Find gold holding
        GoldSovereign gold = goldRepo.findById(goldId)
                .orElseThrow(() -> new RuntimeException("Gold holding not found"));

        // Step 3: Must be PENDING
        if (!gold.getStatus().equals("PENDING"))
            return "Gold request is not in PENDING state";

        // Step 4: Reject
        gold.setStatus("REJECTED");
        gold.setRejectionReason(obj.getRejectionReason() != null
                ? obj.getRejectionReason() : "Rejected by bank");
        goldRepo.save(gold);
        // Notify customer
        User user = userRepo.findById(gold.getUserId()).orElse(null);
        if (user != null) notify(user.getId(), "❌ Your gold purchase was rejected. Reason: " + gold.getRejectionReason());

        return "Gold request rejected. Reason: " + gold.getRejectionReason();
    }

    // ─────────────────────────────────────────
    // BANK - Approve gold redeem
    // ─────────────────────────────────────────

    @PostMapping("/bank/gold/redeem-approve/{goldId}/{bankId}")
    public String approveRedeem(@PathVariable int goldId, @PathVariable int bankId)
    {
        // Step 1: Verify bank
        String err = verifyBank(bankId);
        if (err != null) return err;

        // Step 2: Find gold holding
        GoldSovereign gold = goldRepo.findById(goldId)
                .orElseThrow(() -> new RuntimeException("Gold holding not found"));

        // Step 3: Must be REDEEM_REQUESTED
        if (!gold.getStatus().equals("REDEEM_REQUESTED"))
            return "No redeem request found for this gold holding";

        // Step 4: Find user
        User user = userRepo.findById(gold.getUserId())
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Step 5: Refund original buy amount
        user.setBalance(user.getBalance() + gold.getTotalAmount());
        userRepo.save(user);

        // Step 6: Mark as REDEEMED
        gold.setStatus("REDEEMED");
        goldRepo.save(gold);

        // Step 7: Save transaction
        Transaction t = new Transaction();
        t.setUserId(user.getId());
        t.setUsername(user.getUsername());
        t.setType("GOLD_REDEEM");
        t.setAmount(gold.getTotalAmount());
        t.setCurrBalance(user.getBalance());
        t.setDescription("Gold redeemed: " + gold.getGrams() + "g. ₹" + gold.getTotalAmount() + " credited back.");
        transactionRepo.save(t);
        // Notify customer
        notify(user.getId(), "✅ Your gold redeem approved. ₹" + gold.getTotalAmount() + " credited back!");

        return "Gold redeemed! ₹" + gold.getTotalAmount() + " credited to " + user.getUsername() + "'s account.";
    }

    @PostMapping("/bank/fd/break-reject/{fdId}/{bankId}")
    public String rejectBreak(@PathVariable int fdId, @PathVariable int bankId,
                              @RequestBody FdActionDto obj) {
        String err = verifyBank(bankId);
        if (err != null) return err;

        FixedDeposit fd = fixedDepositRepo.findById(fdId)
                .orElseThrow(() -> new RuntimeException("FD not found"));

        if (!fd.getStatus().equals("BREAK_REQUESTED"))
            return "No break request found for this FD";

        // Revert back to ACTIVE
        fd.setStatus("ACTIVE");
        fd.setRejectionReason(obj.getRejectionReason() != null
                ? obj.getRejectionReason() : "Break request rejected by bank");
        fixedDepositRepo.save(fd);

        User user = userRepo.findById(fd.getUserId()).orElse(null);
        if (user != null)
            notify(user.getId(), "❌ Your FD break request was REJECTED. Reason: "
                    + fd.getRejectionReason() + ". Your FD continues as normal.");

        return "Break request rejected. FD #" + fdId + " is ACTIVE again.";
    }

    @PostMapping("/bank/gold/redeem-reject/{goldId}/{bankId}")
    public String rejectRedeem(@PathVariable int goldId, @PathVariable int bankId,
                               @RequestBody GoldActionDto obj) {
        String err = verifyBank(bankId);
        if (err != null) return err;

        GoldSovereign gold = goldRepo.findById(goldId)
                .orElseThrow(() -> new RuntimeException("Gold holding not found"));

        if (!gold.getStatus().equals("REDEEM_REQUESTED"))
            return "No redeem request found for this gold holding";

        // Revert back to ACTIVE
        gold.setStatus("ACTIVE");
        gold.setRejectionReason(obj.getRejectionReason() != null
                ? obj.getRejectionReason() : "Redeem rejected by bank");
        goldRepo.save(gold);

        User user = userRepo.findById(gold.getUserId()).orElse(null);
        if (user != null)
            notify(user.getId(), "❌ Your gold redemption request was REJECTED. Reason: "
                    + gold.getRejectionReason() + ". Your holdings remain unchanged.");

        return "Gold redeem rejected. Holding #" + goldId + " is ACTIVE again.";
    }
}