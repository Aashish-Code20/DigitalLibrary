DIGITAL LIBRARY MANAGEMENT SYSTEM - SETUP & RUN GUIDE

TECHNOLOGIES
- Frontend: HTML, CSS, JavaScript
- Backend: Java 17 + Jakarta Servlets (Jakarta EE 10)
- Database: MySQL 8.0 (database: digital_library)
- Database Connectivity: JDBC (mysql-connector-j + PreparedStatement)
- Web Server: Apache Tomcat 10.1
- Build Tool: Maven Wrapper (mvnw.cmd)

1. DATABASE SETUP
- Ensure MySQL is running on localhost:3306.
- Your existing `digital_library` database and `books` table (with its 3 books) are preserved.
- `database/schema.sql` creates only the additional required tables (`students`, `admins`, `issued_books`) if they do not exist, and seeds a default admin:
    Username: admin
    Password: (documented in your setup notes; default demo password is admin123)

2. CONFIGURE YOUR LOCAL MYSQL PASSWORD (NO HARDCODED PASSWORDS IN JAVA)
Choose EITHER Option A or Option B:
- Option A (Recommended for local Tomcat):
  Open `src/main/resources/db.properties` and enter your MySQL password:
    db.password=YOUR_MYSQL_PASSWORD
- Option B (Environment variable):
  Set `DB_PASSWORD` in Windows Environment Variables or in Tomcat's `bin/setenv.bat`:
    set DB_PASSWORD=YOUR_MYSQL_PASSWORD

3. BUILD THE WAR PACKAGE USING MAVEN WRAPPER
Open PowerShell or Command Prompt inside `D:\Digital Library\DigitalLibrary_Project\DigitalLibrary`:
    .\mvnw.cmd clean package
This compiles with Java 17 and creates:
    target\DigitalLibrary.war

4. DEPLOY TO APACHE TOMCAT 10.1
- Stop Tomcat if running (`bin\shutdown.bat`).
- Copy `target\DigitalLibrary.war` to:
    C:\Servers\apache-tomcat-10.1.63-windows-x64\Tomcat\webapps\
- Start Tomcat (`bin\startup.bat`).
- Open in your browser:
    http://localhost:8080/DigitalLibrary/
