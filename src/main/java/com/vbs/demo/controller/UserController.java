package com.vbs.demo.controller;

import com.vbs.demo.dto.Blockdto;
import com.vbs.demo.dto.Displaydto;
import com.vbs.demo.dto.Loginfdto;
import com.vbs.demo.dto.UpdateDto;
import com.vbs.demo.models.Notification;
import com.vbs.demo.models.Transaction;
import com.vbs.demo.models.User;
import com.vbs.demo.repositiores.NotificationRepo;
import com.vbs.demo.repositiores.TransactionRepo;
import com.vbs.demo.repositiores.UserRepo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@CrossOrigin(origins = "*")

public class UserController {
    @Autowired
    UserRepo userRepo;

    @Autowired
    NotificationRepo notificationRepo;

    @Autowired
    TransactionRepo transactionRepo;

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

    @PostMapping("/register")
    public String register(@RequestBody User user) {
        userRepo.save(user);

        // notify customer — welcome message
        notify(user.getId(), "🎉 Welcome to VBS, @" + user.getUsername() + "! Your account is ready.");

        // notify all admins — new registration
        notifyAllAdmins("👤 New customer @" + user.getUsername() + " just joined VBS!");

        return "Signup Successful";
    }

    @PostMapping("/login")
    public String login(@RequestBody Loginfdto u) {

        // Step 1 — find user
        User user = userRepo.findByUsername(u.getUsername());
        if (user == null) {
            return "User not found";
        }
        // Step 1.5 — check if account is blocked
        if ("BLOCKED".equals(user.getStatus())) {
            return "BLOCKED:" + user.getBlockReason();
        }

        // Step 2 — check role
        if (!u.getRole().equals(user.getRole())) {
            return "role not found";
        }

        // Step 3 — check if account is locked
        if (user.isLocked()) {
            if (user.getLockedUntil() != null &&
                    LocalDateTime.now().isBefore(user.getLockedUntil())) {
                return "Account locked. Try again after 30 minutes.";
            } else {
                // lock expired — reset
                user.setLocked(false);
                user.setFailedAttempts(0);
                user.setLockedUntil(null);
                userRepo.save(user);
            }
        }

        // Step 4 — check password
        if (!u.getPassword().equals(user.getPassword())) {
            int attempts = user.getFailedAttempts() + 1;
            user.setFailedAttempts(attempts);

            if (attempts >= 3) {
                user.setLocked(true);
                user.setLockedUntil(LocalDateTime.now().plusMinutes(30));
                userRepo.save(user);

                // notify all admins
                notifyAllAdmins("⚠️ @" + user.getUsername() +
                        " has 3 failed login attempts — account locked!");

                return "Account locked after 3 failed attempts. Try again after 30 minutes.";
            }

            userRepo.save(user);
            return "Password incorrect. " + (3 - attempts) + " attempts remaining.";
        }

        // Step 5 — successful login — reset attempts
        user.setFailedAttempts(0);
        user.setLocked(false);
        user.setLockedUntil(null);
        userRepo.save(user);

        return String.valueOf(user.getId());
    }

    @GetMapping("/get-details/{id}")
    public Displaydto display(@PathVariable int id) {
        User user = userRepo.findById(id).orElseThrow(() -> new RuntimeException("user not found"));
        Displaydto displaydto = new Displaydto();
        displaydto.setUsername(user.getUsername());
        displaydto.setBalance(user.getBalance());
        return displaydto;
    }

    @PostMapping("/update")
    public String update(@RequestBody UpdateDto obj) {
        User user = userRepo.findById(obj.getId()).orElseThrow(() -> new RuntimeException("Wrong id "));

        if (obj.getKey().equalsIgnoreCase("name")) {
            if (user.getName().equalsIgnoreCase(obj.getNewValue())) return "Cannot be same";
            user.setName(obj.getNewValue());

            // notify customer
            notify(user.getId(), "📝 Your name has been updated successfully.");
            // notify admins
            notifyAllAdmins("📝 @" + user.getUsername() + " updated their name.");

        } else if (obj.getKey().equalsIgnoreCase("password")) {
            if (user.getPassword().equalsIgnoreCase(obj.getNewValue())) return "Cannot be same";
            user.setPassword(obj.getNewValue());

            // notify customer
            notify(user.getId(), "🔐 Your password was changed. If this wasn't you, contact support immediately.");
            // notify admins
            notifyAllAdmins("📝 @" + user.getUsername() + " updated their password.");

        } else if (obj.getKey().equalsIgnoreCase("email")) {
            if (user.getEmail().equalsIgnoreCase(obj.getNewValue())) return "Cannot be same";
            User user2 = userRepo.findByEmail(obj.getNewValue());
            if (user2 != null) return "Email already exists";
            user.setEmail(obj.getNewValue());

            // notify customer
            notify(user.getId(), "📧 Your email has been updated successfully.");
            // notify admins
            notifyAllAdmins("📝 @" + user.getUsername() + " updated their email.");

        } else {
            return "invalid value";
        }

        userRepo.save(user);
        return "Update done Successfully";
    }

    @GetMapping("/users")
    public List<User> getAllUsers(@RequestParam String sortBy, @RequestParam String order) {
        String field;
        switch (sortBy) {
            case "balance":  field = "balance";  break;
            case "name":     field = "name";     break;
            case "username": field = "username"; break;
            default:         field = "id";       break;
        }
        Sort sort;
        if (order.equalsIgnoreCase("desc"))
            sort = Sort.by(field).descending();
        else
            sort = Sort.by(field).ascending();

        return userRepo.findAllByRole("customer", sort);
    }

    @GetMapping("/users/{keyword}")
    public List<User> searchUsers(@PathVariable String keyword) {
        return userRepo.findByUsernameContainingIgnoreCaseAndRole(keyword, "customer");
    }

    @PostMapping("/add/{adminId}")
    public String addUser(@RequestBody User user, @PathVariable int adminId) {
        User admin = userRepo.findById(adminId).orElseThrow(() -> new RuntimeException("Admin not found"));
        if (!admin.getRole().equalsIgnoreCase("admin"))
            return "Unauthorized";

        if (userRepo.findByUsername(user.getUsername()) != null)
            return "Username already exists";

        if (!user.getRole().equalsIgnoreCase("customer"))
            return "Unauthorized — can only add customers";

        userRepo.save(user);


// save initial deposit transaction if balance > 0
        if (user.getBalance() > 0) {
            Transaction t = new Transaction();
            t.setUserId(user.getId());
            t.setUsername(user.getUsername());
            t.setType("DEPOSIT");
            t.setAmount(user.getBalance());
            t.setCurrBalance(user.getBalance());
            t.setDescription("Initial account balance on account creation");
            transactionRepo.save(t);
        }

        // notify new customer — welcome
        notify(user.getId(), "🎉 Welcome to VBS, @" + user.getUsername() + "! Your account was created by admin.");

        // notify all admins
        notifyAllAdmins("👤 Admin @" + admin.getUsername() + " added new customer @" + user.getUsername());

        return "User added successfully";
    }


    @DeleteMapping("/delete-user/{userId}/admin/{adminId}")
    public String deleteUser(@PathVariable int userId, @PathVariable int adminId) {
        User admin = userRepo.findById(adminId).orElseThrow(() -> new RuntimeException("Admin not found"));
        if (!admin.getRole().equalsIgnoreCase("admin"))
            return "Unauthorized";

        User user = userRepo.findById(userId).orElseThrow(() -> new RuntimeException("User not found"));

        if (!user.getRole().equalsIgnoreCase("customer"))
            return "Unauthorized — cannot delete admin or bank users";

        // must be blocked before deleting
        if (!"BLOCKED".equals(user.getStatus()))
            return "Cannot delete active account — block the user first";

        if (user.getBalance() > 0)
            return "Please empty account before deleting";

        // notify all admins — who deleted whom
        notifyAllAdmins("🗑️ @" + admin.getUsername() + " deleted customer @" + user.getUsername());

        userRepo.delete(user);
        return "User deleted successfully";
    }

/* ── BLOCK USER ── */
    @PostMapping("/block-user/{userId}/admin/{adminId}")
    public String blockUser(@PathVariable int userId,
                            @PathVariable int adminId,
                            @RequestBody Blockdto obj) {

        // Step 1 — verify admin
        User admin = userRepo.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        if (!admin.getRole().equalsIgnoreCase("admin"))
            return "Unauthorized";

        // Step 2 — find user
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Step 3 — only customers can be blocked
        if (!user.getRole().equalsIgnoreCase("customer"))
            return "Cannot block admin or bank users";

        // Step 4 — already blocked check
        if ("BLOCKED".equals(user.getStatus()))
            return "User is already blocked";

        // Step 5 — block
        user.setStatus("BLOCKED");
        user.setBlockReason(obj.getReason());
        userRepo.save(user);

        // Step 6 — notify customer
        notify(user.getId(), "🔒 Your account has been blocked. Reason: "
                + obj.getReason() + ". Contact support to appeal.");

        // Step 7 — notify all admins
        notifyAllAdmins("🔒 @" + admin.getUsername()
                + " blocked @" + user.getUsername()
                + ". Reason: " + obj.getReason());

        return "User @" + user.getUsername() + " blocked successfully.";
    }

    /* ── UNBLOCK USER ── */
    @PostMapping("/unblock-user/{userId}/admin/{adminId}")
    public String unblockUser(@PathVariable int userId,
                              @PathVariable int adminId) {

        // Step 1 — verify admin
        User admin = userRepo.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin not found"));
        if (!admin.getRole().equalsIgnoreCase("admin"))
            return "Unauthorized";

        // Step 2 — find user
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        // Step 3 — not blocked check
        if (!"BLOCKED".equals(user.getStatus()))
            return "User is not blocked";

        // Step 4 — unblock
        user.setStatus("ACTIVE");
        user.setBlockReason(null);
        userRepo.save(user);

        // Step 5 — notify customer
        notify(user.getId(), "✅ Your account has been unblocked! Welcome back @"
                + user.getUsername());

        // Step 6 — notify all admins
        notifyAllAdmins("✅ @" + admin.getUsername()
                + " unblocked @" + user.getUsername());

        return "User @" + user.getUsername() + " unblocked successfully.";
    }
}