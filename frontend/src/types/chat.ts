/**谁说的：用户orAI */
export type ChatRole = "user" | "ai";

/**一条聊天消息 */
export interface ChatMessage {
  /**唯一标识，用于v-for的：key，必须稳定 */
  id: string;
  role: ChatRole;
  content: string;
  /**创建时间（毫秒时间戳），展示时才格式化 */
  createdAt: number;
  /**是否是错误提示（AI角色但内容为错误信息时用，样式会变红） */
  error?: boolean;
}
