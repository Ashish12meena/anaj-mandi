# Mandi — Backend

Spring Boot 4.2 (Java 23, Maven, YAML; layered architecture) backend for the Grain Trading & Mandi Firm Management System.

First put your database password in `.env` (`DB_PASSWORD=...`). Every setting is listed there;
the committed template is `.env.example`.

```powershell
cd D:\Project\mandi\backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"   # http://localhost:8080; creates or upgrades the tables by itself
```

Full documentation: [docs/README.md](docs/README.md)
