<script setup lang="ts">
import { computed, nextTick, ref } from "vue";
import ChatInput from "./components/ChatInput.vue";
import MessageBubble from "./components/MessageBubble.vue";
import { chat } from "./api/chat";
import type { ChatMessage } from "./types/chat";

/** 生成唯一 id：优先用浏览器原生 API，降级用时间戳+随机数 */
function nextId(): string {
  if (typeof crypto !== "undefined" && "randomUUID" in crypto) {
    return crypto.randomUUID();
  }
  return `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

/** 欢迎语：页面一打开就有内容，不是一片空白 */
function welcomeMessage(): ChatMessage {
  return {
    id: nextId(),
    role: "ai",
    content:
      "你好！我是公司知识库助手。你可以问我「住宿标准是多少」「报销流程是怎样的」这类问题。",
    createdAt: Date.now(),
  };
}

const messages = ref<ChatMessage[]>([welcomeMessage()]);
const loading = ref(false);

/**
 * computed：由其他响应式数据"算出来"的值。
 * messages 变了，它自动重新计算，不用手动同步。
 */
const isEmpty = computed(() => messages.value.length === 0);

/** 消息列表容器的 DOM 引用（ref 加在元素上，拿到的就是该元素） */
const listRef = ref<HTMLElement | null>(null);

/** 滚到底部 */
function scrollToBottom() {
  // nextTick：等 Vue 把新消息渲染到 DOM 之后再滚动，
  // 否则 scrollHeight 还是旧的，滚不到最新那条
  nextTick(() => {
    const el = listRef.value;
    if (el) el.scrollTop = el.scrollHeight;
  });
}

/** 发送消息（由子组件 emit('send') 触发） */
async function handleSend(text: string) {
  // 双保险：请求中忽略重复点击（按钮 disabled 之外再挡一层）
  if (loading.value) return;

  // 1) 先把用户消息放进数组 → 界面立刻显示（不用等后端）
  messages.value.push({
    id: nextId(),
    role: "user",
    content: text,
    createdAt: Date.now(),
  });
  scrollToBottom();

  loading.value = true;

  try {
    // 2) 调后端（await 会等 Promise 完成）
    const answer = await chat(text);
    messages.value.push({
      id: nextId(),
      role: "ai",
      content: answer,
      createdAt: Date.now(),
    });
  } catch (e) {
    // 3) 失败也作为一条"AI 消息"插入，error:true 让它显示成红色
    messages.value.push({
      id: nextId(),
      role: "ai",
      content: e instanceof Error ? e.message : "未知错误",
      createdAt: Date.now(),
      error: true,
    });
  } finally {
    // 4) 无论成功失败都要复位 loading
    loading.value = false;
    scrollToBottom();
  }
}

/** 清空对话（保留欢迎语） */
function clearChat() {
  messages.value = [welcomeMessage()];
}
</script>

<template>
  <div class="app">
    <!-- 顶部栏 -->
    <header class="header">
      <div class="title">
        <h1>知识库助手</h1>
        <span class="subtitle">RAG · Qwen Max</span>
      </div>
      <button class="ghost" :disabled="isEmpty" @click="clearChat">
        清空会话
      </button>
    </header>

    <!-- 消息列表 -->
    <main ref="listRef" class="list">
      <!-- :key 用 message.id，不要用 index：
           index 在插入/删除时会变，Vue 会复用错元素，导致状态错乱 -->
      <MessageBubble v-for="msg in messages" :key="msg.id" :message="msg" />
      <!-- 思考中动画：只在请求进行时出现 -->
      <div v-if="loading" class="typing">
        <div class="avatar">AI</div>
        <div class="dots"><span></span><span></span><span></span></div>
      </div>
    </main>

    <!-- 输入区 -->
    <footer>
      <ChatInput :disabled="loading" @send="handleSend" />
    </footer>
  </div>
</template>

<style scoped>
.app {
  height: 100vh; /*占满视口高度*/
  display: flex; /*三段式布局：头/列表/输入*/
  flex-direction: column;
  background: #f6f8fa;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 20px;
  border-bottom: 1px solid #7399c0;
  background: #fff;
}
.title h1 {
  margin: 0;
  font-size: 18px;
}
.subtitle {
  font-size: 12px;
  color: #8c959f;
}
.ghost {
  padding: 6px 12px;
  border: 1px solid #d0d7de;
  border-radius: 6px;
  background: #fff;
  color: #57606a;
  font-size: 13px;
  cursor: pointer;
}
.ghost:disabled {
  opacity: 0.5;
  cursor: not-allowed;
} /**暂时没用*/
.list {
  /**flex:1让他吃掉剩余空间；overflow-y:auto使内容超出时出现滚动条*/
  flex: 1;
  overflow-y: auto;
  padding: 20px 16px;
  /**消息内容最大宽度，避免超宽屏一行太长 */
  max-width: 860px;
  width: 100%;
  margin: 0 auto;
}
.typing {
  display: flex;
  gap: 10px;
  align-items: center;
  margin-bottom: 18px;
}
.typing .avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: #57606a;
  color: #fff;
  font-size: 13px;
  display: flex;
  align-items: center;
  justify-content: center;
}
.dots {
  display: flex;
  gap: 4px;
  padding: 14px 16px;
  background: #fff;
  border: 1px solid #d0d7de;
  border-radius: 10px;
}
.dots span {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #8c959f;
  animation: blink 1.2s infinite ease-in-out;
}
.dots span:nth-child(2) {
  animation-delay: 0.2s;
}
.dots span:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes blink {
  0%,
  80%,
  100% {
    opacity: 0.25;
  }
  40% {
    opacity: 1;
  }
}
</style>
