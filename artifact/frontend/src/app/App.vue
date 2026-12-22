<script setup lang="ts">
import { computed, watchEffect } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import {
  NConfigProvider,
  NDropdown,
  NLayout,
  NLayoutContent,
  NLayoutFooter,
  NLayoutHeader,
  NMessageProvider,
  dateEnUS,
  dateTrTR,
  enUS,
  trTR,
} from 'naive-ui'
import { PERMISSIONS, UserMenu, useSessionStore } from '@/features/auth'
import DisclaimerNotice from '@/shared/ui/DisclaimerNotice.vue'
import { useAppTheme } from '@/shared/theme/useAppTheme'
import LocaleSwitcher from '@/shared/ui/LocaleSwitcher.vue'

const { t, locale } = useI18n()
const route = useRoute()
const session = useSessionStore()
// Bare pages show no navigation; so does everything while a password change is forced.
const bare = computed(() => Boolean(route.meta.bare) || session.mustChangePassword)
// /reports/:id is still the Reports page.
const reportsActive = computed(() => route.name === 'report')
const router = useRouter()
const adminActive = computed(() => route.path.startsWith('/admin'))
const adminOptions = computed(() =>
  [
    { label: t('nav.users'), key: 'users', permission: PERMISSIONS.userRead },
    { label: t('nav.roles'), key: 'roles', permission: PERMISSIONS.roleManage },
  ].filter((option) => session.can(option.permission)),
)
const version = __APP_VERSION__

const { theme, overrides } = useAppTheme()
const naiveLocale = computed(() => (locale.value === 'tr' ? trTR : enUS))
const naiveDateLocale = computed(() => (locale.value === 'tr' ? dateTrTR : dateEnUS))

watchEffect(() => {
  document.documentElement.lang = locale.value
  document.title = t('app.title')
})
</script>

<template>
  <NConfigProvider
    :theme="theme"
    :theme-overrides="overrides"
    :locale="naiveLocale"
    :date-locale="naiveDateLocale"
  >
    <NMessageProvider>
      <NLayout class="app">
        <NLayoutHeader bordered class="app__header">
          <div class="app__header-row">
            <RouterLink to="/" class="app__brand">{{ t('app.title') }}</RouterLink>
            <nav v-if="!bare && session.user" class="app__nav">
              <RouterLink :to="{ name: 'dashboard' }">{{ t('nav.dashboard') }}</RouterLink>
              <RouterLink v-if="session.can(PERMISSIONS.analysisRead)" :to="{ name: 'analyses' }">{{
                t('nav.analyses')
              }}</RouterLink>
              <RouterLink
                v-if="session.can(PERMISSIONS.analysisRun)"
                :to="{ name: 'new-analysis' }"
                >{{ t('nav.newAnalysis') }}</RouterLink
              >
              <RouterLink
                v-if="session.can(PERMISSIONS.analysisRead)"
                :to="{ name: 'reports' }"
                :class="{ 'router-link-exact-active': reportsActive }"
                >{{ t('nav.reports') }}</RouterLink
              >
              <RouterLink v-if="session.can(PERMISSIONS.settingsRead)" :to="{ name: 'settings' }">{{
                t('nav.settings')
              }}</RouterLink>
              <NDropdown
                v-if="adminOptions.length > 0"
                trigger="click"
                :options="adminOptions"
                @select="(name: string) => router.push({ name })"
              >
                <button
                  type="button"
                  :class="['app__nav-button', { 'app__nav-button--active': adminActive }]"
                >
                  {{ t('nav.admin') }}
                </button>
              </NDropdown>
            </nav>
            <span v-else class="app__nav" />
            <UserMenu v-if="!route.meta.bare" />
            <RouterLink
              v-if="!session.user && route.name !== 'login'"
              :to="{ name: 'login' }"
              class="app__login"
              >{{ t('landing.login') }}</RouterLink
            >
            <LocaleSwitcher />
          </div>
          <DisclaimerNotice compact class="app__disclaimer" />
        </NLayoutHeader>
        <NLayoutContent :class="['app__content', { 'app__content--wide': route.meta.wide }]">
          <RouterView />
        </NLayoutContent>
        <NLayoutFooter class="app__footer">
          <RouterLink :to="{ name: 'about' }">{{ t('nav.about') }}</RouterLink>
          · {{ t('app.version', { version }) }}
        </NLayoutFooter>
      </NLayout>
    </NMessageProvider>
  </NConfigProvider>
</template>

<style>
.app {
  min-height: 100vh;
}

.app__header {
  padding: 0 16px 6px;
}

.app__header-row {
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 16px;
  height: 48px;
}

.app__header-row > * {
  align-self: center;
}

.app__disclaimer {
  margin-top: 0;
}

.app__footer a {
  color: inherit;
}

.app__brand {
  flex: none;
  font-weight: 600;
  color: var(--app-text);
  text-decoration: none;
}

.app__login {
  flex: none;
  color: var(--app-textMuted);
  text-decoration: none;
}

.app__nav {
  display: flex;
  align-items: stretch;
  align-self: stretch;
  gap: 16px;
  flex: 1;
  min-width: 0;
  overflow-x: auto;
  scrollbar-width: none;
}

.app__nav a,
.app__nav-button {
  display: inline-flex;
  align-items: center;
  flex: none;
  box-sizing: border-box;
  color: var(--app-textMuted);
  text-decoration: none;
  white-space: nowrap;
  border-bottom: 2px solid transparent;
}

.app__nav a:hover,
.app__nav-button:hover {
  color: var(--app-text);
}

.app__nav a.router-link-exact-active,
.app__nav-button--active {
  color: var(--app-accentText);
  border-bottom-color: var(--app-accent);
}

.app__nav-button {
  background: none;
  border-top: none;
  border-left: none;
  border-right: none;
  font: inherit;
  cursor: pointer;
  padding: 0;
}

.app__content {
  padding: 16px;
  max-width: 1100px;
  margin: 0 auto;
}

/* Below the content, not pinned: nothing to do with the page, so it stays out of the way. */
.app__footer {
  padding: 8px 16px 16px;
  text-align: center;
  font-size: 12px;
  color: var(--app-textMuted);
}

/* Pages with side panes (Reports) use the room a wide screen has. */
.app__content--wide {
  max-width: 1600px;
}
</style>
