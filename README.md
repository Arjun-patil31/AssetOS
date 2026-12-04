# AssetOS – AI-Powered IT Asset Management System

AssetOS is a web-based IT Asset Management System designed to simplify the management, monitoring, and tracking of IT assets within an organization. It provides a centralized platform for managing asset information, employee records, asset allocation, and operational workflows.

Built using Java and Spring Boot, AssetOS focuses on maintainability, scalability, responsive design, and intelligent automation. The application now includes an integrated AI-powered chatbot assistant with optional Google Gemini integration to improve user experience and provide interactive assistance.

## 🚀 Live Demo

**Live Application:** https://assetos-yfim.onrender.com

Explore AssetOS directly through the live application without installing any additional software.

## ✨ Key Features

- **Asset Management:** Maintain and organize IT asset information through a centralized platform.
- **Interactive Dashboard:** View asset information and operational insights.
- **Employee Management:** Support employee-related asset management workflows.
- **Asset Tracking:** Monitor asset allocation, availability, and status.
- **Role-Based Access:** Login options for Admin, Manager, and IT Staff.
- **AI Chatbot Assistant:** Access interactive assistance across application pages.
- **Google Gemini Integration:** Optional generative AI responses through the Gemini API.
- **Built-in AI Assistant:** Provides fallback assistance without requiring an external API key.
- **Responsive Interface:** Modern and user-friendly interface designed for different screen sizes.
- **Cloud Deployment:** Accessible online through Render.

## 🤖 Ask AI – Intelligent Chatbot Assistant

AssetOS introduces an integrated Ask AI chatbot designed to help users navigate the application and understand asset management operations.

### AI Capabilities

- Interactive question-and-answer assistance.
- Guidance on AssetOS features and functionality.
- Assistance with asset management workflows.
- Chatbot accessibility across application pages.
- Optional Google Gemini-powered responses.
- Built-in fallback assistance when an API key is not configured.

The chatbot is designed to make AssetOS more accessible, interactive, and user-friendly.

### Google Gemini Configuration

Google Gemini integration is optional. AssetOS can provide built-in chatbot assistance without an external API key.

To enable Gemini-powered responses:

1. Generate an API key from Google AI Studio: https://aistudio.google.com/apikey
2. Open the Render Dashboard.
3. Navigate to the AssetOS web service.
4. Open the Environment section.
5. Add the following environment variable:

| Environment Variable | Value |
|---|---|
| GEMINI_API_KEY | Your Gemini API key |

6. Save the configuration and redeploy the application.

Never expose your API key in source code or public GitHub repositories.

## 🛠️ Technologies Used

| Technology | Purpose |
|---|---|
| Java 21 | Core programming language |
| Spring Boot | Backend application development |
| Spring Data LDAP | Directory service support dependency |
| Thymeleaf | Server-side HTML templating |
| HTML5 | Web page structure |
| CSS3 | Styling and responsive design |
| JavaScript | Client-side interactivity |
| Google Gemini API | Optional generative AI integration |
| Maven | Dependency management and build automation |
| Docker | Application containerization |
| Git | Version control |
| GitHub | Source code hosting and collaboration |
| Render | Cloud deployment and hosting |
| Google Antigravity | AI-assisted development environment |

## 🏗️ System Architecture

AssetOS follows a Java-based web application architecture consisting of:

- **Presentation Layer:** HTML, CSS, JavaScript, and Thymeleaf.
- **Application Layer:** Spring Boot and Java-based application logic.
- **AI Integration Layer:** Built-in chatbot assistance and optional Google Gemini API integration.
- **Deployment Layer:** Docker containers hosted on Render.

## 🌐 Deployment

AssetOS is deployed on Render using Docker and Java 21.

**Production URL:** https://assetos-yfim.onrender.com

The application is hosted using Render's free instance. Initial loading may take longer after periods of inactivity.

## 💻 Run the Project Locally

### Prerequisites

- Java Development Kit (JDK) 21
- Git
- Internet connection for dependency downloads
- Gemini API key (optional)

### 1. Clone the repository

```bash
git clone https://github.com/Arjun-patil31/AssetOS.git
```

### 2. Navigate to the project directory

```bash
cd AssetOS
```

### 3. Run the application on Windows

```bash
.\mvnw.cmd spring-boot:run
```

Alternatively, build the application:

```bash
.\mvnw.cmd clean package
```

### 4. Access the application

If the application starts successfully, open:

http://localhost:8080

If local execution is unavailable or unsuccessful, use the deployed application:

https://assetos-yfim.onrender.com

## 🔄 Project Updates and Maintenance

AssetOS is an actively evolving project focused on continuous improvement, intelligent automation, and enhanced asset management capabilities.

Recent updates include:

- Integrated Ask AI chatbot assistant.
- Optional Google Gemini API support.
- Built-in chatbot fallback functionality.
- Chatbot accessibility across application pages.

Additional improvements will be introduced as the project evolves.

## 🗺️ Future Roadmap

Planned and potential enhancements include:

- Advanced AI-powered asset recommendations.
- Intelligent asset lifecycle analysis.
- Predictive maintenance assistance.
- Persistent database integration using PostgreSQL or MySQL.
- Advanced asset search, filtering, and sorting.
- Asset assignment, return, and transfer history.
- Automated maintenance scheduling.
- Detailed reports and dashboard analytics.
- Enhanced role-based access control.
- Email notifications and automated alerts.
- QR code and barcode-based asset tracking.
- Improved application security.
- Automated testing and performance optimization.
- Enhanced mobile responsiveness and accessibility.

These enhancements represent future development opportunities and may not be available in the current release
