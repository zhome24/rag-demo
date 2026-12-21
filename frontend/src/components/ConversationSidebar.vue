<script setup lang="ts">
import type { Conversation } from "../api/chat";

/**
 * 侧边栏只负责“展示+抛事件”，不自己发请求、不自己存数据
 * 这样它可以在任何页面复用，测试也简单
 */
defineProps<{
  conversations: Conversation[];
  activeId: number | null;
}>();

const emit = defineEmits<{
  (e: "select", id: number): void;
  (e: "create"): void;
  (e: "remove", id: number): void;
}>();
</script>

<template>
  <aside class="sidebar">
    <button class="new-btn" @click="emit('create')">+新对话</button>
    <ul class="list">
      <li
        v-for="c in conversations"
        :key="c.id"
        class="item"
        :class="{ active: c.id === activeId }"
        @click="emit('select', c.id)"
      >
        <span class="title" :title="c.title">{{ c.title }}</span>
        <!--.stop=阻止事件冒泡：点删除时不要顺带触发外层li的“切换会话”-->
        <button class="del" title="删除" @click.stop="emit('remove', c.id)">
          x
        </button>
      </li>
    </ul>
    <p v-if="conversations.length === 0" class="empty">还没有对话</p>
  </aside>
</template>

<style scoped>
.sidebar {
  width: 240px;
  flex: 0 0 240px; /* 不参与伸缩，固定宽度 */
  border-right: 1px solid #d0d7de;
  background: #f6f8fa;
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  overflow-y: auto;
}

.new-btn {
  padding: 8px;
  border: 1px dashed #8c959f;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-size: 14px;
}

.list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  font-size: 13px;
}

.item:hover {
  background: #eaeef2;
}

.item.active {
  background: #ddf4ff;
  color: #0969da;
  font-weight: 500;
}

.title {
  flex: 1;
  /* 标题太长时显示省略号，而不是把侧边栏撑开 */
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.del {
  border: none;
  background: transparent;
  color: #8c959f;
  cursor: pointer;
  font-size: 14px;
  line-height: 1;
  padding: 2px 4px;
  border-radius: 4px;
}

.del:hover {
  background: #ffebe9;
  color: #cf222e;
}

.empty {
  color: #8c959f;
  font-size: 12px;
  text-align: center;
  margin-top: 16px;
}
</style>
