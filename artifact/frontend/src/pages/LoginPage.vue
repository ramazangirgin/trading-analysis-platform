<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { NCard } from 'naive-ui'
import { LoginForm, safeRedirect, useSessionStore } from '@/features/auth'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const session = useSessionStore()

function leave() {
  void router.replace(safeRedirect(route.query.redirect))
}

// An open session needs no login.
if (session.user) leave()
</script>

<template>
  <div class="login">
    <div class="login__brand">{{ t('app.title') }}</div>
    <NCard :title="t('login.title')" class="login__card">
      <LoginForm @logged-in="leave" />
    </NCard>
    <div class="login__links">
      <RouterLink :to="{ name: 'about' }" class="login__link">{{ t('nav.about') }}</RouterLink>
      <RouterLink :to="{ name: 'dashboard' }" class="login__link">{{
        t('login.backToLanding')
      }}</RouterLink>
    </div>
  </div>
</template>

<style scoped>
.login {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
  padding-top: 48px;
}

.login__brand {
  font-size: 20px;
  font-weight: 700;
  color: var(--app-text);
}

.login__card {
  width: 100%;
  max-width: 360px;
}

.login__links {
  display: flex;
  gap: 16px;
}

.login__link {
  font-size: 13px;
  color: var(--app-textMuted);
}
</style>
