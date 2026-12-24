package com.example.Employee_management_system.mail;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

// Số luồng gửi thư nằm ở spring.task.execution trong application.properties
@Configuration
@EnableAsync
class MailConfig {
}
