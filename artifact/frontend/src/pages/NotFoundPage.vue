<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { NButton, NResult } from 'naive-ui'

const { t } = useI18n()
</script>

<template>
  <NResult class="not-found" status="404" :title="t('notFound.heading')">
    <template #footer>
      <RouterLink to="/" custom v-slot="{ navigate }">
        <NButton @click="navigate">{{ t('notFound.back') }}</NButton>
      </RouterLink>
    </template>
  </NResult>
</template>

<style scoped>
.not-found {
  padding-top: 48px;
  color: var(--app-textMuted);
}
</style>
