package com.vbs.demo.controller;

import com.vbs.demo.dto.GoldDtos.GoldDto;
import com.vbs.demo.dto.GoldDtos.GoldRedeemDto;
import com.vbs.demo.models.GoldSovereign;
import com.vbs.demo.models.Notification;
import com.vbs.demo.models.User;
import com.vbs.demo.repositiores.GoldRepo;
import com.vbs.demo.repositiores.NotificationRepo;
import com.vbs.demo.repositiores.TransactionRepo;
import com.vbs.demo.repositiores.UserRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@CrossOrigin(origins = "*")
public class GoldController {

    @Autowired
    GoldRepo goldRepo;
    @Autowired
    UserRepo userRepo;
    @Autowired
    TransactionRepo transactionRepo;
    @Autowired
    NotificationRepo notificationRepo;

    private static final double MIN_BALANCE = 500.0;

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



    @PostMapping("/gold/buy")
    public String buyGold(@RequestBody GoldDto obj)
    {

        User user = userRepo.findById(obj.getUserId()).orElseThrow(() -> new RuntimeException("User not found"));


        if (!user.getRole().equalsIgnoreCase("customer"))
            return "Only customers can buy Gold";


        if (obj.getGrams() < 1)
            return "Minimum purchase is 1 gram";


        if (user.getBalance() - obj.getTotalAmount() < MIN_BALANCE)
            return "Insufficient balance. Minimum 500 must remain in account";


        GoldSovereign gold = new GoldSovereign();
        gold.setUserId(user.getId());
        gold.setGrams(obj.getGrams());
        gold.setPricePerGram(obj.getPricePerGram());
        gold.setTotalAmount(obj.getTotalAmount());
        gold.setStatus("PENDING");
        goldRepo.save(gold);

        // Step 6: Notify all bank users
        notifyAllBanks("🥇 New gold purchase of " + obj.getGrams() + "g from @" + user.getUsername());

        return "Gold purchase request submitted! Awaiting bank approval.";
    }



    @GetMapping("/gold/{userId}")
    public List<GoldSovereign> getMyGold(@PathVariable int userId)
    {
        return goldRepo.findAllByUserId(userId);
    }



    @PostMapping("/gold/redeem-request")
    public String redeemRequest(@RequestBody GoldRedeemDto obj)
    {

        GoldSovereign gold = goldRepo.findById(obj.getGoldId()).orElseThrow(() -> new RuntimeException("Gold holding not found"));


        if (gold.getUserId() != obj.getUserId())
            return "This gold holding does not belong to you";


        if (!gold.getStatus().equals("ACTIVE"))
            return "Only ACTIVE gold holdings can be redeemed";


        gold.setStatus("REDEEM_REQUESTED");
        goldRepo.save(gold);


        User u = userRepo.findById(obj.getUserId()).orElse(null);
        String uname = u != null ? "@" + u.getUsername() : "User #" + gold.getUserId();
        notifyAllBanks("💰 Gold redemption request from " + uname + " for " + gold.getGrams() + "g. Awaiting approval.");

        return "Redeem request submitted. Awaiting bank approval.";
    }


    @GetMapping("/gold/all")
    public List<GoldSovereign> getAllGold()
    {
        return goldRepo.findAll();
    }
}