package AssetOS.controller;

import AssetOS.model.User;
import AssetOS.service.AiChatService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class AiChatController {

    private final AiChatService aiChatService;

    public AiChatController(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status(HttpServletRequest request) {
        User currentUser = (User) request.getAttribute("currentUser");
        return ResponseEntity.ok(aiChatService.chat("", List.of(), currentUser));
    }

    @PostMapping("/chat")
    @SuppressWarnings("unchecked")
    public ResponseEntity<Map<String, Object>> chat(@RequestBody Map<String, Object> payload,
                                                    HttpServletRequest request) {
        User currentUser = (User) request.getAttribute("currentUser");
        String message = payload != null && payload.get("message") != null
                ? payload.get("message").toString()
                : "";
        List<Map<String, String>> history = (payload != null && payload.get("history") instanceof List<?> rawList)
                ? (List<Map<String, String>>) rawList
                : List.of();
        return ResponseEntity.ok(aiChatService.chat(message, history, currentUser));
    }
}
