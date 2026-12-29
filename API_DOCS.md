# Hostel Management System — API Documentation

All client requests go through the **API Gateway** at:
`http://localhost:8080`

Protected endpoints require:
```text
Authorization: Bearer <accessToken>
```

---

## 1. Auth Service (`/api/auth`)

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register/student` | Public | Register a new `STUDENT` account |
| `POST` | `/api/auth/register/warden` | `ADMIN` | Create a new `WARDEN` account |
| `POST` | `/api/auth/login` | Public | Login (`ADMIN`, `WARDEN`, `STUDENT`) |
| `POST` | `/api/auth/refresh` | Public | Rotate refresh token & issue new tokens |
| `POST` | `/api/auth/logout` | Public | Revoke refresh token & clear cookie |
| `GET` | `/api/auth/validate` | Public | Check if Bearer access token is valid |
| `GET` | `/api/auth/health` | Public | Service health check |

### Default Seeded Admin
- **Email:** `admin@hms.com`
- **Password:** `admin123`

### Register / Login Request & Response
- **Register (`POST /api/auth/register/student` or `/warden`):**
  ```json
  {
    "fullName": "John Doe",
    "email": "john@hms.com",
    "password": "password123"
  }
  ```
- **Login (`POST /api/auth/login`):**
  ```json
  {
    "email": "john@hms.com",
    "password": "password123"
  }
  ```
- **AuthResponse (`200` / `201`):** *(also sets `HttpOnly` cookie `refresh_token` on student register, login, and refresh)*
  ```json
  {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "refreshToken": "raw-refresh-token",
    "userId": 2,
    "fullName": "John Doe",
    "email": "john@hms.com",
    "role": "STUDENT"
  }
  ```
- **Refresh / Logout (`POST /api/auth/refresh` or `/logout`):**
  Reads `refresh_token` cookie automatically, or accepts:
  ```json
  {
    "refreshToken": "raw-refresh-token"
  }
  ```

---

## 2. Room Service (`/api/rooms`)

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/rooms` | `ADMIN`, `WARDEN` | Create room & auto-generate `B1`..`Bn` beds |
| `GET` | `/api/rooms` | Authenticated | Paginated/filtered list of rooms |
| `GET` | `/api/rooms/available` | Authenticated | Paginated list of `AVAILABLE` rooms |
| `GET` | `/api/rooms/{roomId}` | Authenticated | Get room details + all beds |
| `PUT` | `/api/rooms/{roomId}` | `ADMIN`, `WARDEN` | Update room info/fee/status |
| `DELETE` | `/api/rooms/{roomId}` | `ADMIN`, `WARDEN` | Delete empty room (`occupiedBeds == 0`) |
| `PATCH` | `/api/rooms/{roomId}/beds/{bedId}/status` | `ADMIN`, `WARDEN` | Set bed `AVAILABLE` or `MAINTENANCE` |
| `POST` | `/api/rooms/{roomId}/beds/{bedId}/select` | `STUDENT` | Select an available bed (publishes `hms.room.allocated`) |
| `POST` | `/api/rooms/{roomId}/beds/{bedId}/vacate` | `ADMIN`, `WARDEN` | Vacate an occupied bed |
| `GET` | `/api/rooms/my-bed` | `STUDENT` | View logged-in student's allocated room & bed |
| `GET` | `/api/rooms/health` | Public | Service health check |

### Query Filters for `GET /api/rooms`
- `hostelName` (string), `roomType` (`SINGLE` | `DOUBLE` | `TRIPLE` | `FOUR_SHARING`), `status` (`AVAILABLE` | `FULL` | `MAINTENANCE`), `hasAc` (`true` | `false`), `page`, `size`, `sort`.

### Create Room (`POST /api/rooms`)
```json
{
  "hostelName": "Boys Hostel A",
  "block": "Block A",
  "floor": 1,
  "roomNumber": "101",
  "roomType": "DOUBLE",
  "capacity": 2,
  "monthlyFee": 5000.00,
  "hasAc": true,
  "hasAttachedBathroom": true,
  "description": "Corner room near stairs"
}
```

### Select Bed (`POST /api/rooms/{roomId}/beds/{bedId}/select`)
- No request body required (`studentId` and `studentEmail` come from JWT).
- Returns `MyBedResponse` (`200 OK`) and triggers Kafka email notifications to Student, Warden, and Admin.

---

## 3. Fee Service (`/api/fees`)

| Method | Endpoint | Access | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/fees/my-room` | `STUDENT` | Generate monthly invoice for allocated room |
| `POST` | `/api/fees/{invoiceId}/pay` | `STUDENT` (own), `ADMIN`, `WARDEN` | Pay invoice (publishes `hms.fee.paid`) |
| `GET` | `/api/fees/my-fees` | `STUDENT` | Paginated list of student's own invoices |
| `POST` | `/api/fees` | `ADMIN`, `WARDEN` | Manually create an invoice |
| `GET` | `/api/fees` | `ADMIN`, `WARDEN` | Paginated search across all invoices |
| `GET` | `/api/fees/{invoiceId}` | Owner `STUDENT`, `ADMIN`, `WARDEN` | Get single invoice details |
| `POST` | `/api/fees/{invoiceId}/cancel` | `ADMIN`, `WARDEN` | Cancel an unpaid invoice |
| `GET` | `/api/fees/health` | Public | Service health check |

### Generate My Room Fee (`POST /api/fees/my-room`)
```json
{
  "billingMonth": "2026-12"
}
```

### Pay Invoice (`POST /api/fees/{invoiceId}/pay`)
```json
{
  "paymentMethod": "UPI",
  "transactionReference": "UPI-987654321",
  "notes": "Paid December hostel fee"
}
```
*(Valid `paymentMethod`: `UPI`, `CARD`, `NET_BANKING`, `CASH`. `transactionReference` & `notes` are optional.)*

---

## 4. Notification Service (`/api/notifications`)

Runs on port `8086` and consumes Kafka topics `hms.room.allocated` and `hms.fee.paid`.

| Method | Endpoint | Port | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/notifications/logs` | `8086` | Paginated notification logs (optional `?recipientEmail=`) |
| `GET` | `/api/notifications/health` | `8086` | Service health check |
| `GET` | `/actuator/health` | `8083`, `8084`, `8086` | Spring Boot Actuator health check |

---

## Standard Error Response Format (`400` / `401` / `403` / `404` / `409`)

```json
{
  "timestamp": "2026-12-29T08:50:00Z",
  "status": 409,
  "error": "Conflict",
  "message": "Email is already registered",
  "path": "/api/auth/register/student"
}
```
