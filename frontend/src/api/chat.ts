import { request } from "./request";
/**
 * 后端POST /api/chat的请求体
 * 和Java的ChatRequest record 对应
 */
export interface ChatPayload {
  message: string;
}

/**
 * 提问，返回模型的文字回答
 * @param message 用户问题
 * @returns 答案字符串
 * 用法:const answer=await chat('住宿标准是多少')
 */
export function chat(message: string): Promise<string> {
  return request<string>({
    //注意：baseURL已经是'/api'，这里只写'/chat'
    //最终请求地址=/api/chat
    url: "/chat",
    method: "post",
    //第二个泛型参数不需要写，axios会按data推断
    data: { message } satisfies ChatPayload,
  });
}
