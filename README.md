# Pravah Application

Full stack application with Spring Boot Backend and React Frontend.

## Project Structure
- `backend/`: Spring Boot Java application
- `frontend/`: React Vite application

## Prerequisites
- Java 17+
- Node.js 18+
- PostgreSQL (or Neon.tech account)

## How to Run Locally

### Backend
1. Open a terminal in `backend/`
2. Run: `./mvnw spring-boot:run`
   * Note: You need to configure database credentials in `backend/src/main/resources/application.properties` first.

### Frontend
1. Open a terminal in `frontend/`
2. Run: `npm run dev`

## One IDE, Two Terminals Workflow
You can open this root `Pravah` folder in a single IDE (VS Code, IntelliJ). To run both simultaneously:

1.  **Open Terminal 1** (Backend):
    ```bash
    cd backend
    ./mvnw spring-boot:run
    ```
    *Runs on: http://localhost:8080*

2.  **Open Terminal 2** (Frontend):
    - Click "+" to open a new terminal tab.
    ```bash
    cd frontend
    npm run dev
    ```
    *Runs on: http://localhost:5173*

## GitHub Setup (First Time)
1. Create a new repository on GitHub (e.g., `pravah-app`).
2. Run the following commands in the root `Pravah` folder:
   ```bash
   git remote add origin https://github.com/<YOUR-USERNAME>/pravah-app.git
   git branch -M main
   git push -u origin main
   ```
