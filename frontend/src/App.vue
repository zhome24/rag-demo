<script setup lang="ts">
import { computed, nextTick, ref, onMounted } from "vue";
import ChatInput from "./components/ChatInput.vue";
import MessageBubble from "./components/MessageBubble.vue";
import { chat, listConversations, listMessages } from "./api/chat";
import type { ChatMessage } from "./types/chat";
import type { ApiMessage } from "./api/chat";

const messages = ref<ChatMessage[]>([]);
const loading = ref(false);
/**当前会话id;null表示还没建会话 */
const conversationId = ref<number | null>(null);
const isEmpty = computed(() => messages.value.length === 0);
const listRef = ref<HTMLElement | null>(null);
function scrollToBottom() {
  nextTick(() => {
    const el = listRef.value;
    if (el) el.scrollTop = el.scrollHeight;
  });
}

/**后端消息->前端消息：id转字符串、时间字符串转时间戳 */
function toChatMessage(m: ApiMessage): ChatMessage {
  return {
    id: String(m.id),
    role: m.role,
    content: m.content,
    createdAt: new Date(m.createdAt).getTime(),
  };
}

/**启动时恢复最近一个会话的历史（刷新页面不丢对话） */
onMounted(async () => {
  try {
    const conversations = await listConversations();
    const latest = conversations[0];
    if (!latest) return;
    conversationId.value = latest.id;
    const history = await listMessages(latest.id);
    messages.value = history.map(toChatMessage);
    scrollToBottom();
  } catch (e) {
    //数据库还没准备好或后端没起，静默即可，用户仍可以开始新对话
    console.warn("加载历史失败", e);
  }
});

async function handleSend(text: string) {
  if (loading.value) return;
  messages.value.push({
    id: `tmp-${Date.now()}`,
    role: "user",
    content: text,
    createdAt: Date.now(),
  });
  scrollToBottom();
  loading.value = true;

  try {
    const result = await chat(text, conversationId.value);
    conversationId.value = result.conversationId;
    messages.value.push({
      id: `ai-${Date.now()}`,
      role: "ai",
      content: result.answer,
      createdAt: Date.now(),
    });
  } catch (e) {
    //失败也变成一条消息，用户能看见
    messages.value.push({
      id: `err-${Date.now()}`,
      role: "ai",
      content: e instanceof Error ? e.message : "未知错误",
      createdAt: Date.now(),
      error: true,
    });
  } finally {
    loading.value = false;
    scrollToBottom();
  }
}

/**清空=开一个新对话（旧会话仍在数据库里 */
function clearChat() {
  messages.value = [];
  conversationId.value = null;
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
