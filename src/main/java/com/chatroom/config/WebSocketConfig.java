package com.chatroom.config;

import com.chatroom.handler.ChatWebSocketHandler;
import com.chatroom.service.RoomService;
import com.chatroom.service.UserService;
import com.chatroom.util.JwtUtil;
import com.chatroom.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.support.HttpSessionHandshakeInterceptor;

import java.util.Map;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final JwtUtil jwtUtil;
    private final UserService userService;
    private final RoomService roomService;

    public WebSocketConfig(
            ChatWebSocketHandler chatWebSocketHandler,
            JwtUtil jwtUtil,
            UserService userService,
            RoomService roomService
    ) {
        this.chatWebSocketHandler = chatWebSocketHandler;
        this.jwtUtil = jwtUtil;
        this.userService = userService;
        this.roomService = roomService;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(chatWebSocketHandler, "/ws/chat/{roomId}")
                .addInterceptors(webSocketHandshakeInterceptor())
                .setAllowedOriginPatterns("http://localhost:5173", "http://127.0.0.1:5173");
    }

    @Bean
    public HttpSessionHandshakeInterceptor webSocketHandshakeInterceptor() {
        return new HttpSessionHandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes
            ) {
                if (!(request instanceof ServletServerHttpRequest servletRequest)) {
                    return false;
                }

                HttpServletRequest nativeRequest = servletRequest.getServletRequest();
                String token = nativeRequest.getParameter("token");
                if (token == null || !jwtUtil.validateToken(token)) {
                    return false;
                }

                String username = jwtUtil.getUsernameFromToken(token);
                String[] uriParts = nativeRequest.getRequestURI().split("/");
                String roomId = uriParts[uriParts.length - 1];
                User user = userService.findByUsername(username);
                String userId = user.getUserId();
                String displayName = user.getNickname() != null && !user.getNickname().trim().isEmpty()
                        ? user.getNickname().trim()
                        : user.getUsername();

                try {
                    roomService.checkUserInRoom(roomId, userId);
                } catch (RuntimeException e) {
                    return false;
                }

                attributes.put("username", username);
                attributes.put("userId", userId);
                attributes.put("roomId", roomId);
                attributes.put("displayName", displayName);
                attributes.put("avatar", user.getAvatar());
                return true;
            }
        };
    }
}
