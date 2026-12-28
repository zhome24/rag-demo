<script setup lang="ts">
import { computed, nextTick, ref, onMounted, reactive } from "vue";
import ChatInput from "./components/ChatInput.vue";
import MessageBubble from "./components/MessageBubble.vue";
import {
  chat,
  listConversations,
  listMessages,
  deleteConversation,
  createConversation,
  streamChat,
} from "./api/chat";
import type { ChatMessage } from "./types/chat";
import type { ApiMessage, Conversation } from "./api/chat";
import ConversationSidebar from "./components/ConversationSidebar.vue";

const messages = ref<ChatMessage[]>([]);
const loading = ref(false);
/**当前会话id;null表示还没建会话 */
const conversationId = ref<number | null>(null);
const isEmpty = computed(() => messages.value.length === 0);
const listRef = ref<HTMLElement | null>(null);
const conversations = ref<Conversation[]>([]);

/**是否已经开始收到第一个字（用来控制“三点动画”何时小时） */
const streaming = ref(false);

/**拉会话列表（新建/发送/删除后都要刷新） */
async function loadConversaions() {
  try {
    conversations.value = await listConversations();
  } catch (e) {
    console.warn("加载会话列表失败", e);
  }
}

/**打开某个会话：清空当前消息，拉他的历史 */
async function selectConversation(id: number) {
  if (id === conversationId.value) return;
  conversationId.value = id;
  try {
    const history = await listMessages(id);
    messages.value = history.map(toChatMessage);
    scrollToBottom();
  } catch (e) {
    messages.value = [];
    console.warn("加载历史失败", e);
  }
}

/**新建：后端建一条空会话，然后切换过去 */
async function newConversation() {
  try {
    const conv = await createConversation();
    await loadConversaions();
    conversationId.value = conv.id;
    messages.value = [];
  } catch (e) {
    console.warn("新建会话失败", e);
  }
}

/**删除：后端删除，再刷新列表；如果删的是当前会话，回到空状态 */
async function removeConversation(id: number) {
  try {
    await deleteConversation(id);
    await loadConversaions();
    if (conversationId.value === id) {
      conversationId.value = null;
      messages.value = [];
    }
  } catch (e) {
    console.warn("删除会话失败", e);
  }
}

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

/**启动：拉列表+打开最近一个会话 */
onMounted(async () => {
  await loadConversaions();
  const latest = conversations.value[0];
  if (latest) {
    await selectConversation(latest.id);
  }
});

async function handleSend(text: string) {
  if (loading.value) return;
  streaming.value = false;
  //1.用户消息
  messages.value.push({
    id: `u-${Date.now()}`,
    role: "user",
    content: text,
    createdAt: Date.now(),
  });
  scrollToBottom();

  //2.先放一个空的AI气泡，后面往里追加
  //注意：拿到对象引用，后续改成它的content,Vue会自动更新视图
  const aiMessage = reactive<ChatMessage>({
    id: `a-${Date.now()}`,
    role: "ai",
    content: "",
    createdAt: Date.now(),
  });
  messages.value.push(aiMessage);
  scrollToBottom();
  loading.value = true;

  try {
    await streamChat(text, conversationId.value, {
      onMeta: (id) => {
        conversationId.value = id;
      },
      onDelta: (chunk) => {
        streaming.value = true;
        aiMessage.content += chunk;
        scrollToBottom();
      },
      onError: (msg) => {
        aiMessage.content = msg;
        aiMessage.error = true;
      },
    });
    await loadConversaions(); //新会话/标题变化同步到侧边栏
  } catch (e) {
    aiMessage.content = e instanceof Error ? e.message : "未知错误";
    aiMessage.error = true;
  } finally {
    loading.value = false;
    streaming.value = false;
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
    <!--左侧导航-->
    <ConversationSidebar
      :conversations="conversations"
      :active-id="conversationId"
      @select="selectConversation"
      @create="newConversation"
      @remove="removeConversation"
    />
    <!-- 右侧聊天区-->
    <div class="chat">
      <header class="header">
        <h1>知识库助手</h1>
        <span class="subtitle">RAG · Qwen Max</span>
      </header>

      <main ref="listRef" class="list">
        <template v-for="msg in messages" :key="msg.id">
          <MessageBubble
            v-if="msg.role === 'user' || msg.content"
            :message="msg"
          />
        </template>
        <div v-if="loading && !streaming" class="typing">
          <div class="avatar">AI</div>
          <div class="dots"><span></span><span></span><span></span></div>
        </div>
      </main>

      <footer>
        <ChatInput :disabled="loading" @send="handleSend" />
      </footer>
    </div>
  </div>
</template>

<style scoped>
.app {
  height: 100vh; /*占满视口高度*/
  display: flex; /*三段式布局：头/列表/输入*/
}
.chat {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
}

.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0px 20px;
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
