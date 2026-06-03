# Virtual Banking System

A full-stack banking management web application built using **Java, Spring Boot, MySQL, HTML, CSS, and JavaScript**.

This project simulates basic digital banking operations such as role-based login, customer management, deposits, withdrawals, fund transfers, passbook history, fixed deposit requests, gold sovereign requests, and admin-side account control.

---

## Tech Stack

| Layer        | Technologies                |
| ------------ | --------------------------- |
| Frontend     | HTML, CSS, JavaScript       |
| Backend      | Java, Spring Boot           |
| Database     | MySQL                       |
| Architecture | MVC Architecture, REST APIs |
| Build Tool   | Maven                       |

---

## Key Features

* Role-based access for **Admin**, **Bank Manager**, and **Customer**
* User registration and login flow
* Deposit, withdrawal, and fund transfer operations
* Passbook and transaction history
* Admin-side customer management
* Account block and unblock functionality
* Fixed Deposit request and approval flow
* Gold Sovereign request and approval flow
* Notification support for important banking actions

---

## Project Architecture

```mermaid
flowchart TD
    A[User Interface<br>HTML CSS JavaScript] --> B[Spring Boot Backend]

    B --> C1[User Controller]
    B --> C2[Transaction Controller]
    B --> C3[Bank Controller]
    B --> C4[FD Controller]
    B --> C5[Gold Controller]
    B --> C6[Notification Controller]

    C1 --> D[Repository Layer]
    C2 --> D
    C3 --> D
    C4 --> D
    C5 --> D
    C6 --> D

    D --> E[(MySQL Database)]

    E --> F1[Users]
    E --> F2[Transactions]
    E --> F3[Fixed Deposits]
    E --> F4[Gold Sovereign Requests]
    E --> F5[Notifications]
```

---

## Main Modules

| Module             | Description                                                 |
| ------------------ | ----------------------------------------------------------- |
| Authentication     | Handles login, role verification, and account status checks |
| Customer Dashboard | Allows customers to perform banking operations              |
| Transactions       | Handles deposit, withdrawal, transfer, and passbook history |
| Admin Panel        | Allows admin to add, block, unblock, and manage customers   |
| Bank Dashboard     | Handles FD and Gold Sovereign request approvals             |
| Notifications      | Sends updates for important banking activities              |

---

## Learning Outcomes

Through this project, I practiced:

* Building REST APIs using Spring Boot
* Connecting frontend pages with backend services
* Performing database operations using MySQL
* Applying MVC architecture in a Java web application
* Managing role-based workflows in a banking system

---

## Future Improvements

* Add JWT-based authentication
* Improve dashboard UI and responsiveness
* Add transaction search and filters
* Add downloadable account statements
* Deploy the project online

---

## Author

**Pranati Shah**

* GitHub: [pranatishah123](https://github.com/pranatishah123)

---

## Note

This project was created for learning and academic purposes to understand the basic workflow of a digital banking management system.
