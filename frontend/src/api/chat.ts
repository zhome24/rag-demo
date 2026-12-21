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
  conversation: number;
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
