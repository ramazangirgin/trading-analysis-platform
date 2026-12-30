<script setup lang="ts">
import { computed, h, onMounted, ref } from 'vue'
import {
  NAlert,
  NButton,
  NDataTable,
  NPopconfirm,
  NSpace,
  NTag,
  NTooltip,
  useMessage,
  type DataTableColumns,
} from 'naive-ui'
import { useSessionStore } from '@/features/auth'
import { ApiError } from '@/shared/api/error'
import type { Role, User } from '@/shared/api/types'
import { useLabels } from '@/shared/composables/useLabels'
import { usersApi } from '../api'
import { disableBlocked } from '../model/guardRails'
import { limitsView } from '../model/limits'
import { userStatus } from '../model/userStatus'
import CreateUserDialog from './CreateUserDialog.vue'
import EditRolesDialog from './EditRolesDialog.vue'
import LimitsDialog from './LimitsDialog.vue'
import OneTimePasswordDialog from './OneTimePasswordDialog.vue'
import ResetPasswordDialog from './ResetPasswordDialog.vue'

/** Admin → Users: every user with their roles and status; with `canManage` also the changes. */
const props = defineProps<{ canManage: boolean; currentUserId: string }>()
const { t, error: errorLabel, dateTime } = useLabels()
const message = useMessage()
const users = ref<User[]>([])
const roles = ref<Role[]>([])
const busy = ref<{ id: string; action: 'enable' | 'disable' | 'unlock' } | null>(null)
const failure = ref<unknown>(null)

const creating = ref(false)
const editing = ref<User | null>(null)
const limiting = ref<User | null>(null)
const resetting = ref<User | null>(null)
const issued = ref<{ username: string; password: string | null } | null>(null)
const endsSession = ref(false)
const session = useSessionStore()

async function load() {
  try {
    ;[users.value, roles.value] = await Promise.all([usersApi.list(), usersApi.listRoles()])
    failure.value = null
  } catch (e) {
    failure.value = e
  }
}

async function failed(e: unknown) {
  message.error(errorLabel(e))
  if (e instanceof ApiError && e.errorCode === 'concurrent_update') await load()
}

function isBusy(user: User, action: 'enable' | 'disable' | 'unlock') {
  return busy.value?.id === user.id && busy.value.action === action
}

async function setEnabled(user: User, enabled: boolean) {
  busy.value = { id: user.id, action: enabled ? 'enable' : 'disable' }
  try {
    await usersApi.update(user.id, { enabled, version: user.version })
    await load()
  } catch (e) {
    await failed(e)
  } finally {
    busy.value = null
  }
}

async function unlock(user: User) {
  busy.value = { id: user.id, action: 'unlock' }
  try {
    await usersApi.unlock(user.id)
    await load()
  } catch (e) {
    await failed(e)
  } finally {
    busy.value = null
  }
}

async function created(user: User, oneTimePassword: string | null) {
  creating.value = false
  issued.value = { username: user.username, password: oneTimePassword }
  await load()
}

async function passwordReset(user: User, oneTimePassword: string | null) {
  resetting.value = null
  issued.value = { username: user.username, password: oneTimePassword }
  // The reset ended the caller's own session: reloading would log them out before they see the password.
  if (user.id === props.currentUserId) endsSession.value = true
  else await load()
}

async function closeIssued() {
  issued.value = null
  if (!endsSession.value) return
  try {
    await session.logout()
  } catch {
    window.location.assign('/login')
  }
}

async function rolesSaved() {
  editing.value = null
  await load()
}

async function rolesStale(e: unknown) {
  editing.value = null
  await failed(e)
}

async function limitsSaved() {
  limiting.value = null
  await load()
}

async function limitsStale(e: unknown) {
  limiting.value = null
  await failed(e)
}

function disableAction(user: User) {
  const reason = disableBlocked(user, props.currentUserId, users.value, roles.value)
  const label = () => t('users.actions.disable')
  if (reason) {
    // The span takes the hover: a disabled button swallows mouse events.
    return h(
      NTooltip,
      {},
      {
        trigger: () =>
          h('span', { style: 'display: inline-block' }, [
            h(
              NButton,
              { size: 'small', secondary: true, disabled: true, style: 'pointer-events: none' },
              label,
            ),
          ]),
        default: () => t(`users.guard.${reason}`),
      },
    )
  }
  return h(
    NPopconfirm,
    { onPositiveClick: () => setEnabled(user, false) },
    {
      trigger: () =>
        h(
          NButton,
          { size: 'small', secondary: true, type: 'warning', loading: isBusy(user, 'disable') },
          label,
        ),
      default: () => t('users.disableConfirm', { username: user.username }),
    },
  )
}

const columns = computed<DataTableColumns<User>>(() => [
  { title: t('users.columns.username'), key: 'username', width: 130 },
  {
    title: t('users.columns.roles'),
    key: 'roles',
    render: (user) =>
      h(NSpace, { size: 4 }, () =>
        user.roles.map((role) => h(NTag, { size: 'small', bordered: false }, () => role.name)),
      ),
  },
  {
    title: t('users.columns.limits'),
    key: 'limits',
    width: 145,
    render: (user) => {
      const view = limitsView(user, roles.value)
      if (view.kind === 'unlimited') {
        return h(NTag, { size: 'small', bordered: false, type: 'info' }, () =>
          t('users.limits.unlimited'),
        )
      }
      return h(NSpace, { size: 4 }, () => [
        h('span', view.text),
        view.kind === 'default'
          ? h(NTag, { size: 'small', bordered: false }, () => t('users.limits.defaultTag'))
          : null,
      ])
    },
  },
  {
    title: t('users.columns.status'),
    key: 'status',
    render: (user) => {
      const status = userStatus(user)
      return h(NSpace, { size: 4 }, () => [
        h(
          NTag,
          {
            size: 'small',
            bordered: false,
            type: status === 'active' ? 'success' : status === 'locked' ? 'warning' : 'default',
          },
          () => t(`users.status.${status}`),
        ),
        user.mustChangePassword
          ? h(NTag, { size: 'small', bordered: false, type: 'info' }, () => t('users.oneTimeTag'))
          : null,
      ])
    },
  },
  {
    title: t('users.columns.lastLogin'),
    key: 'lastLoginAt',
    width: 105,
    render: (user) => (user.lastLoginAt ? dateTime(user.lastLoginAt) : t('users.neverLoggedIn')),
  },
  {
    title: t('users.columns.created'),
    key: 'createdAt',
    width: 105,
    render: (user) => dateTime(user.createdAt),
  },
  ...(props.canManage
    ? [
        {
          title: t('users.columns.actions'),
          key: 'actions',
          width: 250,
          render: (user: User) =>
            h(NSpace, { size: 4 }, () => [
              h(NButton, { size: 'small', onClick: () => (editing.value = user) }, () =>
                t('users.actions.editRoles'),
              ),
              h(NButton, { size: 'small', onClick: () => (limiting.value = user) }, () =>
                t('users.actions.limits'),
              ),
              user.enabled
                ? disableAction(user)
                : h(
                    NPopconfirm,
                    { onPositiveClick: () => setEnabled(user, true) },
                    {
                      trigger: () =>
                        h(
                          NButton,
                          { size: 'small', secondary: true, loading: isBusy(user, 'enable') },
                          () => t('users.actions.enable'),
                        ),
                      default: () => t('users.enableConfirm', { username: user.username }),
                    },
                  ),
              h(NButton, { size: 'small', onClick: () => (resetting.value = user) }, () =>
                t('users.actions.resetPassword'),
              ),
              user.locked
                ? h(
                    NButton,
                    {
                      size: 'small',
                      loading: isBusy(user, 'unlock'),
                      onClick: () => unlock(user),
                    },
                    () => t('users.actions.unlock'),
                  )
                : null,
            ]),
        },
      ]
    : []),
])

onMounted(load)
</script>

<template>
  <NSpace vertical :size="12">
    <NAlert v-if="failure" type="error" :title="t('users.loadFailed')">
      {{ errorLabel(failure) }}
    </NAlert>
    <div v-if="canManage">
      <NButton type="primary" @click="creating = true">{{ t('users.newUser') }}</NButton>
    </div>
    <NDataTable
      :columns="columns"
      :data="users"
      :row-key="(user: User) => user.id"
      :bordered="false"
      size="small"
      :scroll-x="900"
    />
    <CreateUserDialog
      :show="creating"
      :roles="roles"
      @close="creating = false"
      @created="created"
    />
    <EditRolesDialog
      :show="editing !== null"
      :user="editing"
      :users="users"
      :roles="roles"
      :current-user-id="currentUserId"
      @close="editing = null"
      @saved="rolesSaved"
      @stale="rolesStale"
    />
    <LimitsDialog
      :show="limiting !== null"
      :user="limiting"
      @close="limiting = null"
      @saved="limitsSaved"
      @stale="limitsStale"
    />
    <ResetPasswordDialog
      :show="resetting !== null"
      :user="resetting"
      :current-user-id="currentUserId"
      @close="resetting = null"
      @reset="passwordReset"
    />
    <OneTimePasswordDialog
      :show="issued !== null"
      :username="issued?.username ?? ''"
      :password="issued?.password ?? null"
      @close="closeIssued"
    />
  </NSpace>
</template>
