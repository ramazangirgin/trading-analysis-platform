<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import DisclaimerNotice from '@/shared/ui/DisclaimerNotice.vue'

const { t } = useI18n()
</script>

<template>
  <section>
    <h1 class="about__title">{{ t('about.title') }}</h1>
    <DisclaimerNotice />
  </section>
</template>

<style scoped>
.about__title {
  margin: 0 0 16px;
  font-size: 20px;
  color: var(--app-text);
}
</style>
