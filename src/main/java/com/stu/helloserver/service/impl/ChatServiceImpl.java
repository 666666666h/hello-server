package com.stu.helloserver.service.impl;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.stu.helloserver.dto.ChatRequestDTO;
import com.stu.helloserver.service.ChatService;
import com.stu.helloserver.vo.ChatResponseVO;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class ChatServiceImpl implements ChatService {

    private final ChatClient chatClient;
    private final StringRedisTemplate stringRedisTemplate;

    // 保留的对话轮数（最近 N 轮）
    private static final int MAX_HISTORY_ROUNDS = 3;

    public ChatServiceImpl(ChatClient.Builder chatClientBuilder,
                           StringRedisTemplate stringRedisTemplate) {
        this.chatClient = chatClientBuilder
                .defaultSystem("你是一名专业、友好、简洁的中文智能助手，请结合历史对话上下文回答问题。")
                .defaultOptions(DashScopeChatOptions.builder()
                        .withTopP(0.7)
                        .build())
                .build();
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public ChatResponseVO chat(ChatRequestDTO requestDTO) {
        String sessionId = requestDTO.getSessionId();
        String currentMessage = requestDTO.getMessage();

        // 1. 校验 sessionId（若为空，可生成默认值或抛异常，这里使用默认值）
        if (sessionId == null || sessionId.trim().isEmpty()) {
            sessionId = "default_session";
        }

        String redisKey = "chat:session:" + sessionId;

        // 2. 读取历史消息（最近 MAX_HISTORY_ROUNDS 轮，每轮格式 "用户：xxx\n助手：yyy"）
        List<String> historyList = stringRedisTemplate.opsForList().range(redisKey, 0, -1);
        StringBuilder historyBuilder = new StringBuilder();
        if (historyList != null && !historyList.isEmpty()) {
            for (String record : historyList) {
                historyBuilder.append(record).append("\n");
            }
        }
        String historyText = historyBuilder.toString();

        // 3. 构造最终提示词（包含历史对话和当前问题）
        String finalPrompt;
        if (historyText.isEmpty()) {
            finalPrompt = currentMessage;
        } else {
            finalPrompt = "以下是历史对话：\n" + historyText + "当前用户问题：" + currentMessage;
        }

        // 4. 调用大模型
        String answer = chatClient.prompt(finalPrompt)
                .call()
                .content();

        // 5. 保存本轮对话到 Redis（格式：用户：xxx\n助手：yyy）
        String record = "用户：" + currentMessage + "\n助手：" + answer;
        stringRedisTemplate.opsForList().rightPush(redisKey, record);

        // 6. 只保留最近 MAX_HISTORY_ROUNDS 轮
        Long size = stringRedisTemplate.opsForList().size(redisKey);
        if (size != null && size > MAX_HISTORY_ROUNDS) {
            // 保留最后 MAX_HISTORY_ROUNDS 条
            stringRedisTemplate.opsForList().trim(redisKey, size - MAX_HISTORY_ROUNDS, size - 1);
        }

        // 7. 返回结果
        return new ChatResponseVO(currentMessage, answer);
    }
}