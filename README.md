
# EasyKhata – Grocery Credit & Deferred Payment Management System

EasyKhata is a full-stack web application designed to help grocery and kirana store owners manage customer credit, track purchases, verify transactions, and record partial or complete payments digitally.

Traditionally, many small grocery stores maintain customer dues in handwritten notebooks. EasyKhata simplifies this process by providing a centralized digital khata system with separate dashboards for administrators and customers.

## Key Features

### Admin Dashboard
- Secure administrator login.
- Register and manage customers.
- Record customer purchases with receipt uploads.
- OTP-based purchase verification.
- View all customer transactions.
- Record full and partial payments.
- Track outstanding balances and payment statuses.
- Monitor transaction and payment history.

### Customer Dashboard
- Secure customer login.
- View personal purchase history.
- Access uploaded purchase receipts.
- Track total outstanding balances.
- View payment history.
- Monitor unpaid, partially paid, and paid transactions.

## Transaction Management

EasyKhata automatically maintains payment statuses:

| Status | Description |
|---|---|
| UNPAID | No payment has been made. |
| PARTIALLY_PAID | A portion of the purchase amount has been paid. |
| PAID | The complete purchase amount has been paid. |

The outstanding balance is calculated automatically based on the purchase amount and payments received.

## OTP Verification

- Generates a six-digit verification code for purchase confirmation.
- Implements OTP expiry.
- Supports resend restrictions and limited verification attempts.
- Stores OTPs securely using password hashing.

**Development mode:** OTP verification can be demonstrated using a development-only code. Real SMS delivery requires integration with an SMS provider.

## Technology Stack

**Frontend**
- React.js
- JavaScript
- HTML5
- CSS3
- Bootstrap
- Axios
- React Router

**Backend**
- Java
- Spring Boot
- Spring MVC
- Spring Data JPA
- Hibernate
- Spring Security
- REST APIs
- Maven

**Database**
- MySQL
- MySQL Workbench

**Development Tools**
- Eclipse IDE
- Visual Studio Code
- Git
- GitHub

## Application Architecture

```text
             EasyKhata Web Application
                       |
                 React Frontend
                       |
                  Axios / REST
                       |
                Spring Boot API
                       |
             Spring Security
                       |
               Spring Data JPA
                       |
                  MySQL Database
```

## Main Modules

1. Authentication and Role Management
2. Customer Management
3. Purchase and Receipt Management
4. OTP Verification
5. Payment Management
6. Outstanding Balance Tracking
7. Transaction and Payment History

## Database Entities

- Admin
- Customer
- Transaction
- Payment
- OTP Verification



## Project Objective

The main objective of EasyKhata is to digitize the traditional credit management process used by small grocery stores. It helps store owners maintain accurate customer records, reduce manual bookkeeping, track outstanding dues, and improve transparency between shopkeepers and customers.

## Future Enhancements

- Integration with an SMS gateway for real OTP delivery.
- Online payment gateway integration.
- Downloadable payment statements and reports.
- Automated payment reminders.
- Advanced analytics and sales reports.

---

**Project:** EasyKhata – Grocery Credit & Deferred Payment Management System

**Developed using:** React.js, Java, Spring Boot, and MySQL
