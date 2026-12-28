import { request } from "./request";
/**后端实体Conversation的返回结构*/
export interface Conversation {
  id: number;
  title: string;
  createdAt: string;
  updatedAt: string;
}

/**后端实体Message的返回结构：createdAt是ISO字符串 */
export interface ApiMessage {
  id: number;
  conversationId: number;
  role: "user" | "ai";
  content: string;
  createdAt: string;
}

/**POST /api/chat的返回 */
export interface ChatAnswer {
  conversationId: number;
  answer: string;
}

/**提问：conversationId为null时后端会自动建会话 */
export function chat(message: string, conversationId: number | null) {
  return request<ChatAnswer>({
    url: "/chat",
    method: "post",
    data: { message, conversationId },
  });
}

/**会话列表 */
export function listConversations() {
  return request<Conversation[]>({ url: "/conversations", method: "get" });
}

/**某会话的历史消息 */
export function listMessages(conversationId: number) {
  return request<ApiMessage[]>({
    url: `/conversations/${conversationId}/messages`,
    method: "get",
  });
}

/**新建会话 */
export function createConversation(title?: string) {
  return request<Conversation>({
    url: "/conversations",
    method: "post",
    data: { title },
  });
}

/**删除会话（连同消息） */
export function deleteConversation(conversationId: number) {
  return request<void>({
    url: `/conversations/${conversationId}`,
    method: "delete",
  });
}

/**流式回调：后端每推一个片段，就调一次onDelta */
export interface StreamHandlers {
  onMeta?: (conversationId: number) => void;
  onDelta: (text: string) => void;
  onDone?: () => void;
  onError?: (message: string) => void;
}

/**流式回答
 * 为什么不用EventSource:它只支持GET，长问题会超URL长度
 * 这里用fetch+ReadableStream手动解析SSE帧，是AI应用的标准做法
 */
export async function streamChat(
  message: string,
  conversationId: number | null,
  handlers: StreamHandlers,
): Promise<void> {
  const response = await fetch("/api/chat/stream", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      Accept: "text/event-stream", // 告诉后端"我要流"
    },
    body: JSON.stringify({ message, conversationId }),
  });

  //非200：后端已经把错误包装成JSON（400/429/500）
  if (!response.ok || !response.body) {
    let msg = `请求失败(HTTP${response.status})`;
    try {
      const data = await response.json();
      if (data?.message) msg = data.message;
    } catch {
      /* 响应不是 JSON，用默认文案 */
    }
    throw new Error(msg);
  }

  const reader = response.body.getReader();
  // stream: true 让 TextDecoder 能处理"一个汉字被切到两个 chunk 里"的情况
  const decoder = new TextDecoder("utf-8");
  let buffer = "";

  while (true) {
    const { value, done } = await reader.read();
    if (done) break;

    buffer += decoder.decode(value, { stream: true });

    // SSE 帧以空行分隔，循环取出所有完整的帧
    let boundary = buffer.indexOf("\n\n");
    while (boundary >= 0) {
      const frame = buffer.slice(0, boundary);
      buffer = buffer.slice(boundary + 2);
      boundary = buffer.indexOf("\n\n");

      let event = "message";
      let data = "";
      for (const line of frame.split("\n")) {
        if (line.startsWith("event:")) event = line.slice(6).trim();
        else if (line.startsWith("data:")) data += line.slice(5).trim();
      }
      if (!data) continue;

      const payload = JSON.parse(data);
      if (event === "meta") handlers.onMeta?.(payload.conversationId);
      else if (event === "delta") handlers.onDelta(payload.text as string);
      else if (event === "done") handlers.onDone?.();
      else if (event === "error") handlers.onError?.(payload.message as string);
    }
  }
}
