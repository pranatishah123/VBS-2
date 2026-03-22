package com.vbs.demo.controller;

import com.vbs.demo.dto.TransactionDto;
import com.vbs.demo.dto.TransferDto;
import com.vbs.demo.models.Notification;
import com.vbs.demo.models.Transaction;
import com.vbs.demo.models.User;
import com.vbs.demo.repositiores.NotificationRepo;
import com.vbs.demo.repositiores.TransactionRepo;
import com.vbs.demo.repositiores.UserRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@CrossOrigin(origins = "*")
public class TransactionController {
    @Autowired
    TransactionRepo transactionRepo;
    @Autowired
    UserRepo userRepo;
    @Autowired
    NotificationRepo notificationRepo;

    private static final double LARGE_TXN_LIMIT = 10000.0;

    /* ── notify a single user ── */
    private void notify(int userId, String message) {
        Notification n = new Notification();
        n.setUserId(userId);
        n.setMessage(message);
        n.setType("INFO");
        n.setRead(false);
        notificationRepo.save(n);
    }

    /* ── notify all admins ── */
    private void notifyAllAdmins(String message) {
        List<User> admins = userRepo.findAllByRole("admin", Sort.unsorted());
        for (User admin : admins) {
            notify(admin.getId(), message);
        }
    }

    @PostMapping("/deposit")
    public String deposit(@RequestBody TransactionDto objT) {
        User user = userRepo.findById(objT.getId()).orElseThrow(() -> new RuntimeException("User not found"));
        double newbalance = user.getBalance() + objT.getAmount();
        user.setBalance(newbalance);
        userRepo.save(user);

        Transaction obj2 = new Transaction();
        obj2.setAmount(objT.getAmount());
        obj2.setUserId(objT.getId());
        obj2.setCurrBalance(newbalance);
        obj2.setUsername(user.getUsername());
        obj2.setDescription("Rs" + objT.getAmount() + "Deposit Successful");
        obj2.setType("DEPOSIT");
        transactionRepo.save(obj2);

        // notify admin if large transaction
        if (objT.getAmount() >= LARGE_TXN_LIMIT) {
            notifyAllAdmins("⚠️ Large deposit of Rs" + objT.getAmount() + " by @" + user.getUsername());
        }

        return "Deposit Successful";
    }

    @PostMapping("/withdraw")
    public String withdraw(@RequestBody TransactionDto obj) {
        User user = userRepo.findById(obj.getId()).orElseThrow(() -> new RuntimeException("Not found"));
        double newBalance = user.getBalance() - obj.getAmount();
        if (newBalance < 0) {
            return "Insufficient Balance";
        }
        user.setBalance(newBalance);
        userRepo.save(user);

        Transaction obj1 = new Transaction();
        obj1.setCurrBalance(newBalance);
        obj1.setAmount(obj.getAmount());
        obj1.setDescription("Rs" + obj.getAmount() + "Withdrawal Successful");
        obj1.setUserId(obj.getId());
        obj1.setUsername(user.getUsername());
        obj1.setType("WITHDRAW");
        transactionRepo.save(obj1);

        // notify admin if large transaction
        if (obj.getAmount() >= LARGE_TXN_LIMIT) {
            notifyAllAdmins("⚠️ Large withdrawal of Rs" + obj.getAmount() + " by @" + user.getUsername());
        }

        return "Withdrawal Successful";
    }

    @PostMapping("/transfer")
    public String transfer(@RequestBody TransferDto obj) {
        User sender = userRepo.findById(obj.getId()).orElseThrow(() -> new RuntimeException("User not found"));
        User rec = userRepo.findByUsername(obj.getUsername());
        if (rec == null) { return "Receiver not found"; }
        // check if receiver is blocked
        if ("BLOCKED".equals(rec.getStatus())) {
            return "Cannot transfer — recipient account is unavailable";
        }
        if (sender.getId() == rec.getId()) {
            return "Self Transaction not Allowed";
        }
        if (obj.getAmount() < 0) {
            return "Invalid Amount";
        }
        double sbalance = sender.getBalance() - obj.getAmount();
        if (sbalance < 0) {
            return "Insufficient balance";
        }
        sender.setBalance(sbalance);
        double rbalance = rec.getBalance() + obj.getAmount();
        rec.setBalance(rbalance);
        userRepo.save(sender);
        userRepo.save(rec);

        Transaction t1 = new Transaction();
        t1.setAmount(obj.getAmount());
        t1.setCurrBalance(sbalance);
        t1.setDescription("Rs" + obj.getAmount() + " Send to user " + rec.getUsername());
        t1.setUserId(sender.getId());
        t1.setUsername(sender.getUsername());
        t1.setType("TRANSFER_SENT");
        transactionRepo.save(t1);

        Transaction t2 = new Transaction();
        t2.setAmount(obj.getAmount());
        t2.setCurrBalance(rbalance);
        t2.setDescription("Rs" + obj.getAmount() + " Received from user " + sender.getUsername());
        t2.setUserId(rec.getId());
        t2.setUsername(rec.getUsername());
        t2.setType("TRANSFER_RECEIVED");
        transactionRepo.save(t2);

        // notify receiver — money received
        notify(rec.getId(), "💸 @" + sender.getUsername() + " sent you Rs" + obj.getAmount() + "!");

        // notify admin if large transaction
        if (obj.getAmount() >= LARGE_TXN_LIMIT) {
            notifyAllAdmins("⚠️ Large transfer of Rs" + obj.getAmount() + " from @" + sender.getUsername() + " to @" + rec.getUsername());
        }

        return "Transfer Done Successfully";
    }

    @GetMapping("/passbook/{id}")
    public List<Transaction> getpassbook(@PathVariable int id) {
        return transactionRepo.findAllByUserId(id);
    }

    @GetMapping("/mini-statement/{id}")
    public List<Transaction> getMiniStatement(@PathVariable int id) {
        return transactionRepo.findTop5ByUserIdOrderByDateDesc(id);
    }

    @GetMapping("/daily-limit/{id}")
    public double getDailyLimit(@PathVariable int id) {
        LocalDate today = LocalDate.now();
        List<Transaction> all = transactionRepo.findAllByUserId(id);
        double usedToday = all.stream()
                .filter(t -> t.getDate() != null
                        && t.getDate().toLocalDate().equals(today)
                        && (t.getType().equals("WITHDRAW") || t.getType().equals("TRANSFER_SENT")))
                .mapToDouble(Transaction::getAmount)
                .sum();
        return 100000.0 - usedToday;
    }

    @GetMapping("/admin/transactions")
    public List<Transaction> getAllTransactions() {
        return transactionRepo.findAll();
    }
}