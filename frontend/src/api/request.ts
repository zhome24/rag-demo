//axios是默认导出（实例和工具都在上面）；AxiosError、AxiosRequestConfig是类型
//用import type引入--它们编译后会被擦除，不会打包进产物
import axios from "axios";
import type { AxiosError, AxiosRequestConfig } from "axios";
/**
 * 后端统一响应体，和Java的Result<T>--对应：
 * {"code":0,"message":"ok","data":...}
 * 用泛型T描述data的真实类型，这样调用处能有类型提示
 */
export interface ApiResult<T> {
  code: number;
  message: string;
  data: T;
}

/**
 * 类型守卫：判断一个值“长得像不像”ApiResult
 * 为什么需要它：代理层（Vite/Nginx）出错时返回的是纯文本或HTML
 * 直接当对象取.message会拿到undefined,还会让判断逻辑混乱
 * 先判形状，在决定怎么解读错误
 */
function isApiResult(data: unknown): data is ApiResult<unknown> {
  return typeof data === "object" && data !== null && "code" in data;
}

/**
 * 创建axios实例
 * 不直接用axios全局对象，而是create一个“带默认配置的副本”：
 * 以后要加token、换vaseURL,只改这里
 */
const service = axios.create({
  //所有请求自动加这个前缀->实际请求/api/xxx,有Vite代理转发到8080
  baseURL: "/api",
  //超时时间（毫秒）。60秒是因为大模型生成答案可能很慢
  // 默认的0（不限）会让请求永远挂着，用户以为卡死
  timeout: 60_000,
  //默认请求头，告诉后端body是JSON
  headers: { "Content-Type": "application/json" },
});

/**
 * 响应拦截器：只处理“HTTP层面失败”的情况，把axios的错误对象
 * 翻译成人类能看懂的中文Error。成功的情况交给下面的request()处理
 */
service.interceptors.response.use(
  //成功：原样返回，不做加工（解包在request里做，类型更干净）
  (response) => response,

  //失败：error.response存在说明服务器有响应（4xx/5xx）、
  //不存在说明请求根本没到达服务器（断网、后端没启动、跨服被拦）
  // 注意泛型：响应体可能是 JSON（后端），也可能是纯文本（代理），
  // 所以这里声明成联合类型，逼着我们自己判断
  (error: AxiosError<unknown>) => {
    const status = error.response?.status;
    const body = error.response?.data;

    // 只有响应体真的像 ApiResult，才认为错误是后端给的
    const fromBackend = isApiResult(body);
    const serverMessage = fromBackend ? body.message : "";

    let message: string;

    if (!error.response) {
      // ① 请求没到达任何服务器
      message =
        error.code === "ECONNABORTED"
          ? "请求超时，模型可能还在生成，请稍后重试"
          : "网络异常，请检查网络连接";
    } else if (!fromBackend) {
      // ② 有响应，但不是后端 JSON → 代理层/网关坏了（后端没启动最常见）
      //    开发时是 Vite（502），生产时是 Nginx（502/504）
      message =
        status === 504
          ? "后端响应超时（网关等待超时）"
          : "后端服务未启动或已断开，请检查 8080 端口";
    } else if (status === 400) {
      message = serverMessage || "参数不合法";
    } else if (status === 404) {
      message = serverMessage || "接口不存在，请检查路径";
    } else if (status === 405) {
      message = "请求方法不支持";
    } else if (status === 415) {
      message = "Content-Type 不被支持";
    } else if (status === 429) {
      message = serverMessage || "提问频繁,请稍后再试";
    } else if (status === 500) {
      message = "服务器内部错误，请查看后端日志";
    } else if (status === 502) {
      message = serverMessage || "调用大模型失败，请稍后重试";
    } else {
      message = serverMessage || `请求失败(HTTP ${status})`;
    }

    return Promise.reject(new Error(message));
  },
);

/**
 * 统一的请求函数
 * 为什么不让拦截器直接返回result.data:
 * 拦截器里改变返回类型,TypeScript会报类型不匹配，需要到处as any
 * 用这个泛型函数，类型是干净的：request<string>(...)返回Promise<string>
 * @param config axios的请求配置
 * @returns 后端data字段的内容(已解包)
 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await service.request<ApiResult<T>>(config);
  const result = response.data;
  if (!isApiResult(result)) {
    throw new Error("响应体不是后端约定的JSON格式");
  }
  //业务失败：HTTP200但code!=0（后端约定0表示成功）
  if (result.code !== 0) {
    throw new Error(result.message || "请求失败");
  }

  return result.data as T;
}
export default service;
