# Hostel Management System — Spring Boot Microservices

## Services & Ports

| Service | Port | Purpose |
| :--- | :--- | :--- |
| `service-registry` | `8761` | Eureka Service Discovery server |
| `api-gateway` | `8080` | Single entry point for React frontend (`http://localhost:8080`) |
| `auth-service` | `8081` | Authentication, JWT, and roles (`ADMIN`, `WARDEN`, `STUDENT`) |
| `student-service` | `8082` | Student profiles and check-in/check-out records |
| `room-service` | `8083` | Hostels, floors, rooms, beds, and room allocation |
| `fee-service` | `8084` | Hostel/mess fee invoices and payment tracking |
| `complaint-service` | `8085` | Maintenance tickets and status updates |
| `notification-service` | `8086` | Email/SMS notifications |

## Package Structure (Per Domain Service)

```text
<service>/
├── pom.xml
└── src/main/
    ├── java/com/hms/<module>/
    │   ├── <Module>ServiceApplication.java
    │   ├── config/
    │   ├── controller/
    │   ├── dto/
    │   ├── entity/
    │   ├── repository/
    │   └── service/
    └── resources/
        └── application.properties
```

## Startup Order

1. Start `service-registry` (`8761`) first.
2. Start `api-gateway` (`8080`) and the domain services (`8081`–`8086`).
3. Visit `http://localhost:8761` to verify all services are registered in Eureka.
