<script setup lang="ts">
import { computed } from 'vue'
import {
  ChatDotSquare,
  ChatLineRound,
  Compass,
  Grid,
  Location,
  Message,
  Moon,
  Plus,
  RefreshLeft,
  Search,
  Setting,
  Sunny,
  SwitchButton,
  User,
  UserFilled
} from '@element-plus/icons-vue'

const props = defineProps<{ name: string }>()

const icons: Record<string, unknown> = {
  plus: Plus,
  history: RefreshLeft,
  members: UserFilled,
  lists: Grid,
  panel: ChatLineRound,
  comments: ChatDotSquare,
  inbox: Message,
  profile: User,
  admin: Setting,
  trips: Compass,
  trip: Location,
  search: Search,
  light: Sunny,
  dark: Moon,
  out: SwitchButton
}

const component = computed(() => icons[props.name] ?? Compass)
</script>

<template>
  <el-icon class="ts-rail-icon"><component :is="component" /></el-icon>
</template>

<style>
.ts-rail-icon {
  flex: 0 0 18px;
  font-size: 16px;
}
</style>
