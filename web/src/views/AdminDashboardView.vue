<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import { dateTime, goodsStatus, money } from '../format'
import { session } from '../session'

const tabs = computed(() => [
  { id: 'overview', label: '运营概览', mark: '01' },
  ...(has('goods:audit') ? [{ id: 'goods', label: '商品管理', mark: '02' }] : []),
  ...(has('user:manage') ? [{ id: 'users', label: '用户管理', mark: '03' }] : []),
  ...(has('category:manage') ? [{ id: 'categories', label: '分类维护', mark: '04' }] : [])
])

const capabilities = ref([])
const overview = ref(null)
const activeTab = ref('overview')
const loadingOverview = ref(true)
const error = ref('')
const notice = ref('')

const goods = reactive(emptyPage())
const goodsFilters = reactive({ keyword: '', status: 'ALL' })
const loadingGoods = ref(false)

const users = reactive(emptyPage())
const userFilters = reactive({ keyword: '', status: 'ALL', roleCode: 'ALL' })
const loadingUsers = ref(false)

const categories = ref([])
const loadingCategories = ref(false)

const goodsDialog = reactive({
  open: false,
  item: null,
  reason: '',
  error: '',
  busy: false
})

const userDialog = reactive({
  open: false,
  item: null,
  nextStatus: 'FROZEN',
  reason: '',
  error: '',
  busy: false
})

const categoryDialog = reactive({
  open: false,
  id: null,
  parentId: '',
  name: '',
  sortNo: 0,
  status: 'ENABLED',
  error: '',
  busy: false
})

const statusOptions = [
  { id: 'ALL', label: '全部状态' },
  { id: 'ON_SALE', label: '在售' },
  { id: 'LOCKED', label: '已预订' },
  { id: 'SOLD', label: '已售出' },
  { id: 'OFF_SHELF', label: '已下架' },
  { id: 'PENDING', label: '待审核' }
]

const userStatusOptions = [
  { id: 'ALL', label: '全部状态' },
  { id: 'ACTIVE', label: '正常' },
  { id: 'PENDING', label: '待认证' },
  { id: 'FROZEN', label: '已冻结' }
]

const userStatus = {
  ACTIVE: '正常',
  PENDING: '待认证',
  FROZEN: '已冻结'
}

const roleNames = {
  ADMIN: '平台管理员',
  AUDITOR: '内容审核员',
  SELLER: '卖家',
  BUYER: '买家'
}

const operationNames = {
  OFF_SHELF_GOODS: '商品下架',
  UPDATE_USER_STATUS: '账号状态',
  CREATE_CATEGORY: '新增分类',
  UPDATE_CATEGORY: '更新分类',
  AUDIT_REPORT: '举报审核',
  CATEGORY_UPDATE: '分类更新'
}

const stats = computed(() => overview.value?.stats || {})

function emptyPage() {
  return {
    items: [],
    page: 0,
    size: 20,
    total: 0,
    totalPages: 0
  }
}

function has(permission) {
  return capabilities.value.includes(permission)
}

function clearFeedback() {
  error.value = ''
  notice.value = ''
}

async function loadOverview(silent = false) {
  if (!silent) loadingOverview.value = true
  try {
    const result = await api.get('/admin/overview')
    overview.value = result
    capabilities.value = result.capabilities || []
    if (!tabs.value.some((tab) => tab.id === activeTab.value)) {
      activeTab.value = 'overview'
    }
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    if (!silent) loadingOverview.value = false
  }
}

async function loadGoods(page = goods.page) {
  if (!has('goods:audit')) return
  loadingGoods.value = true
  clearFeedback()
  try {
    const query = new URLSearchParams({
      page: String(page),
      size: '20'
    })
    if (goodsFilters.keyword.trim()) query.set('keyword', goodsFilters.keyword.trim())
    if (goodsFilters.status !== 'ALL') query.set('status', goodsFilters.status)
    Object.assign(goods, await api.get(`/admin/goods?${query}`))
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    loadingGoods.value = false
  }
}

async function loadUsers(page = users.page) {
  if (!has('user:manage')) return
  loadingUsers.value = true
  clearFeedback()
  try {
    const query = new URLSearchParams({
      page: String(page),
      size: '20'
    })
    if (userFilters.keyword.trim()) query.set('keyword', userFilters.keyword.trim())
    if (userFilters.status !== 'ALL') query.set('status', userFilters.status)
    if (userFilters.roleCode !== 'ALL') query.set('roleCode', userFilters.roleCode)
    Object.assign(users, await api.get(`/admin/users?${query}`))
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    loadingUsers.value = false
  }
}

async function loadCategories() {
  if (!has('category:manage')) return
  loadingCategories.value = true
  clearFeedback()
  try {
    categories.value = await api.get('/admin/categories')
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    loadingCategories.value = false
  }
}

async function selectTab(tab) {
  activeTab.value = tab
  clearFeedback()
  if (tab === 'goods' && !goods.items.length) await loadGoods(0)
  if (tab === 'users' && !users.items.length) await loadUsers(0)
  if (tab === 'categories' && !categories.value.length) await loadCategories()
}

function searchGoods() {
  loadGoods(0)
}

function searchUsers() {
  loadUsers(0)
}

function openGoodsDialog(item) {
  goodsDialog.open = true
  goodsDialog.item = item
  goodsDialog.reason = ''
  goodsDialog.error = ''
  goodsDialog.busy = false
}

function closeGoodsDialog() {
  if (!goodsDialog.busy) goodsDialog.open = false
}

async function confirmGoodsAction() {
  if (goodsDialog.reason.trim().length < 4) {
    goodsDialog.error = '请填写至少 4 个字的处置原因'
    return
  }
  goodsDialog.busy = true
  goodsDialog.error = ''
  try {
    const updated = await api.post(
      `/admin/goods/${goodsDialog.item.id}/off-shelf`,
      { reason: goodsDialog.reason }
    )
    const index = goods.items.findIndex((item) => item.id === updated.id)
    if (index >= 0) goods.items[index] = updated
    goodsDialog.open = false
    notice.value = `商品“${updated.title}”已下架，卖家会收到系统通知。`
    await loadOverview(true)
  } catch (requestError) {
    goodsDialog.error = requestError.message
  } finally {
    goodsDialog.busy = false
  }
}

function nextUserStatus(user) {
  if (user.status === 'ACTIVE') {
    return {
      status: 'FROZEN',
      action: '冻结账号',
      hint: '冻结后，该账号将无法继续使用需要登录的功能。'
    }
  }
  return {
    status: 'ACTIVE',
    action: user.status === 'PENDING' ? '通过账号' : '恢复账号',
    hint: '恢复后，该账号可以重新登录并继续交易。'
  }
}

function openUserDialog(user) {
  const transition = nextUserStatus(user)
  userDialog.open = true
  userDialog.item = user
  userDialog.nextStatus = transition.status
  userDialog.reason = ''
  userDialog.error = ''
  userDialog.busy = false
}

function closeUserDialog() {
  if (!userDialog.busy) userDialog.open = false
}

async function confirmUserAction() {
  if (userDialog.reason.trim().length < 4) {
    userDialog.error = '请填写至少 4 个字的处置原因'
    return
  }
  userDialog.busy = true
  userDialog.error = ''
  try {
    const updated = await api.post(
      `/admin/users/${userDialog.item.id}/status`,
      {
        status: userDialog.nextStatus,
        reason: userDialog.reason
      }
    )
    const index = users.items.findIndex((item) => item.id === updated.id)
    if (index >= 0) users.items[index] = updated
    userDialog.open = false
    notice.value =
      updated.status === 'FROZEN'
        ? `${updated.realName} 的账号已冻结。`
        : `${updated.realName} 的账号已恢复正常。`
    await loadOverview(true)
  } catch (requestError) {
    userDialog.error = requestError.message
  } finally {
    userDialog.busy = false
  }
}

function openCreateCategory() {
  categoryDialog.open = true
  categoryDialog.id = null
  categoryDialog.parentId = ''
  categoryDialog.name = ''
  categoryDialog.sortNo = categories.value.length + 1
  categoryDialog.status = 'ENABLED'
  categoryDialog.error = ''
  categoryDialog.busy = false
}

function openEditCategory(category) {
  categoryDialog.open = true
  categoryDialog.id = category.id
  categoryDialog.parentId = category.parentId ? String(category.parentId) : ''
  categoryDialog.name = category.name
  categoryDialog.sortNo = category.sortNo
  categoryDialog.status = category.status
  categoryDialog.error = ''
  categoryDialog.busy = false
}

function closeCategoryDialog() {
  if (!categoryDialog.busy) categoryDialog.open = false
}

async function saveCategory() {
  if (!categoryDialog.name.trim()) {
    categoryDialog.error = '请填写分类名称'
    return
  }
  categoryDialog.busy = true
  categoryDialog.error = ''
  const payload = {
    parentId: categoryDialog.parentId ? Number(categoryDialog.parentId) : null,
    name: categoryDialog.name,
    sortNo: Number(categoryDialog.sortNo),
    status: categoryDialog.status
  }
  try {
    const updated = categoryDialog.id
      ? await api.put(`/admin/categories/${categoryDialog.id}`, payload)
      : await api.post('/admin/categories', payload)
    categoryDialog.open = false
    notice.value = categoryDialog.id
      ? `分类“${updated.name}”已更新。`
      : `分类“${updated.name}”已创建。`
    await Promise.all([loadCategories(), loadOverview(true)])
  } catch (requestError) {
    categoryDialog.error = requestError.message
  } finally {
    categoryDialog.busy = false
  }
}

function pageLabel(page) {
  return page.totalPages ? `${page.page + 1} / ${page.totalPages}` : '0 / 0'
}

onMounted(async () => {
  await loadOverview()
  if (tabs.value.some((tab) => tab.id === activeTab.value)) {
    await selectTab(activeTab.value)
  }
})
</script>

<template>
  <div class="admin-console page-container">
    <header class="page-heading admin-heading">
      <div>
        <span class="section-index">PLATFORM CONTROL</span>
        <h1>管理中心</h1>
        <p>查看平台运行状态，维护校园交易秩序，并让每一项处置都有记录。</p>
      </div>
      <div class="admin-heading-actions">
        <RouterLink
          v-if="has('report:handle')"
          class="button button-outline button-small"
          to="/admin/reports"
        >
          举报审核台
        </RouterLink>
        <span class="moderator-badge">{{ session.user?.roleCode === 'ADMIN' ? '平台管理员' : '内容审核员' }}</span>
      </div>
    </header>

    <nav class="admin-tabs" aria-label="管理功能">
      <button
        v-for="tab in tabs"
        :key="tab.id"
        type="button"
        :class="{ active: activeTab === tab.id }"
        @click="selectTab(tab.id)"
      >
        <small>{{ tab.mark }}</small>
        {{ tab.label }}
      </button>
      <RouterLink v-if="has('report:handle')" to="/admin/reports">
        <small>05</small>
        举报队列
      </RouterLink>
    </nav>

    <div v-if="notice" class="success-banner admin-feedback">
      <span>✓</span>
      <div>
        <strong>处置已完成</strong>
        <p>{{ notice }} 操作日志已经同步生成。</p>
      </div>
    </div>
    <div v-if="error" class="form-message wide" role="alert">{{ error }}</div>

    <section v-if="activeTab === 'overview'" class="admin-panel">
      <div v-if="loadingOverview" class="admin-overview-skeleton">
        <div v-for="index in 8" :key="index" class="shimmer"></div>
      </div>

      <template v-else-if="overview">
        <div class="admin-stat-grid">
          <article class="admin-stat-card primary">
            <span>注册用户</span>
            <strong>{{ stats.totalUsers }}</strong>
            <p>{{ stats.activeUsers }} 个正常使用 · {{ stats.pendingUsers }} 个待认证</p>
            <i>USERS</i>
          </article>
          <article class="admin-stat-card lime">
            <span>平台商品</span>
            <strong>{{ stats.totalGoods }}</strong>
            <p>{{ stats.onSaleGoods }} 件在售 · {{ stats.soldGoods }} 件已售</p>
            <i>GOODS</i>
          </article>
          <article class="admin-stat-card coral" :class="{ alert: stats.pendingReports > 0 }">
            <span>待处理举报</span>
            <strong>{{ stats.pendingReports }}</strong>
            <p>{{ stats.pendingReports ? '请进入审核队列继续处理' : '当前举报队列已清空' }}</p>
            <i>SAFETY</i>
          </article>
          <article class="admin-stat-card dark">
            <span>完成订单</span>
            <strong>{{ stats.finishedOrders }}</strong>
            <p>累计 {{ stats.totalOrders }} 笔订单</p>
            <i>ORDERS</i>
          </article>
        </div>

        <div class="admin-overview-columns">
          <article class="admin-section-card">
            <header>
              <div>
                <span class="section-index">MARKET HEALTH</span>
                <h2>交易与资金概览</h2>
              </div>
              <span class="admin-sandbox-note">沙箱环境</span>
            </header>
            <div class="admin-money-grid">
              <div>
                <span>已完成交易额</span>
                <strong>{{ money(stats.finishedTradeAmount) }}</strong>
                <small>仅统计状态为已完成的订单</small>
              </div>
              <div>
                <span>累计退款</span>
                <strong>{{ money(stats.refundAmount) }}</strong>
                <small>课程沙箱退款流水</small>
              </div>
              <div>
                <span>待结算金额</span>
                <strong>{{ money(stats.pendingSettlementAmount) }}</strong>
                <small>支付成功但尚未结算</small>
              </div>
            </div>
            <div class="admin-funnel">
              <div>
                <span>在售</span>
                <b>{{ stats.onSaleGoods }}</b>
              </div>
              <i></i>
              <div>
                <span>已预订</span>
                <b>{{ stats.lockedGoods }}</b>
              </div>
              <i></i>
              <div>
                <span>已售出</span>
                <b>{{ stats.soldGoods }}</b>
              </div>
              <i></i>
              <div>
                <span>已下架</span>
                <b>{{ stats.offShelfGoods }}</b>
              </div>
            </div>
          </article>

          <article class="admin-section-card admin-shortcuts">
            <header>
              <div>
                <span class="section-index">QUICK ACTIONS</span>
                <h2>快捷工作区</h2>
              </div>
            </header>
            <button v-if="has('goods:audit')" type="button" @click="selectTab('goods')">
              <span>下架违规商品</span>
              <small>搜索并处置在售商品</small>
              <b>→</b>
            </button>
            <RouterLink v-if="has('report:handle')" to="/admin/reports">
              <span>处理商品举报</span>
              <small>{{ stats.pendingReports }} 条记录正在等待</small>
              <b>→</b>
            </RouterLink>
            <button v-if="has('user:manage')" type="button" @click="selectTab('users')">
              <span>审核与冻结账号</span>
              <small>{{ stats.pendingUsers }} 个账号待认证</small>
              <b>→</b>
            </button>
            <button v-if="has('category:manage')" type="button" @click="selectTab('categories')">
              <span>维护商品分类</span>
              <small>当前 {{ stats.enabledCategories }} 个启用分类</small>
              <b>→</b>
            </button>
          </article>
        </div>

        <article class="admin-section-card admin-log-card">
          <header>
            <div>
              <span class="section-index">AUDIT TRAIL</span>
              <h2>最近操作记录</h2>
            </div>
            <small>最近 12 条管理操作</small>
          </header>
          <div v-if="overview.recentOperations?.length" class="admin-table-wrap">
            <table class="admin-table admin-log-table">
              <thead>
                <tr>
                  <th>时间</th>
                  <th>操作人</th>
                  <th>操作类型</th>
                  <th>处置说明</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="operation in overview.recentOperations" :key="operation.id">
                  <td>{{ dateTime(operation.createdAt) }}</td>
                  <td>{{ operation.operatorName || '系统' }}</td>
                  <td><span class="admin-log-type">{{ operationNames[operation.opType] || operation.opType }}</span></td>
                  <td>{{ operation.detail }}</td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-else class="admin-inline-empty">暂时没有管理操作记录。</div>
        </article>
      </template>
    </section>

    <section v-else-if="activeTab === 'goods'" class="admin-panel">
      <div class="admin-toolbar">
        <form @submit.prevent="searchGoods">
          <label class="admin-search">
            <span>搜索</span>
            <input v-model="goodsFilters.keyword" type="search" placeholder="商品标题、卖家姓名或学号" />
          </label>
          <select v-model="goodsFilters.status" aria-label="商品状态">
            <option v-for="option in statusOptions" :key="option.id" :value="option.id">
              {{ option.label }}
            </option>
          </select>
          <button class="button button-dark button-small" type="submit">查询</button>
        </form>
        <span>共 {{ goods.total }} 件商品</span>
      </div>

      <article class="admin-section-card">
        <div v-if="loadingGoods" class="admin-list-loading">
          <div v-for="index in 6" :key="index" class="shimmer"></div>
        </div>
        <div v-else-if="goods.items.length" class="admin-table-wrap">
          <table class="admin-table admin-goods-table">
            <thead>
              <tr>
                <th>商品</th>
                <th>卖家</th>
                <th>分类</th>
                <th>状态</th>
                <th>数据</th>
                <th>更新时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="item in goods.items" :key="item.id">
                <td>
                  <RouterLink :to="`/goods/${item.id}`" class="admin-goods-cell">
                    <span>
                      <img v-if="item.imageUrl" :src="item.imageUrl" :alt="item.title" />
                      <template v-else>物</template>
                    </span>
                    <div>
                      <strong>{{ item.title }}</strong>
                      <small>#{{ item.id }} · {{ item.conditionLevel }}</small>
                    </div>
                  </RouterLink>
                </td>
                <td>{{ item.sellerName }}</td>
                <td>{{ item.categoryName }}</td>
                <td>
                  <span class="admin-status" :class="`status-${item.status.toLowerCase()}`">
                    {{ goodsStatus[item.status] || item.status }}
                  </span>
                </td>
                <td>
                  <strong>{{ money(item.price) }}</strong>
                  <small>{{ item.viewCount }} 次浏览</small>
                </td>
                <td>{{ dateTime(item.updatedAt) }}</td>
                <td>
                  <button
                    v-if="['ON_SALE', 'PENDING'].includes(item.status)"
                    class="admin-danger-button"
                    type="button"
                    @click="openGoodsDialog(item)"
                  >
                    下架
                  </button>
                  <RouterLink v-else class="admin-row-link" :to="`/goods/${item.id}`">
                    查看
                  </RouterLink>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div v-else class="admin-inline-empty">
          <strong>没有符合条件的商品</strong>
          <span>换一个关键词或状态再试试。</span>
        </div>
        <footer v-if="goods.totalPages" class="admin-pagination">
          <button
            class="button button-ghost button-small"
            type="button"
            :disabled="goods.page === 0"
            @click="loadGoods(goods.page - 1)"
          >
            上一页
          </button>
          <span>{{ pageLabel(goods) }}</span>
          <button
            class="button button-ghost button-small"
            type="button"
            :disabled="goods.page + 1 >= goods.totalPages"
            @click="loadGoods(goods.page + 1)"
          >
            下一页
          </button>
        </footer>
      </article>
    </section>

    <section v-else-if="activeTab === 'users'" class="admin-panel">
      <div class="admin-toolbar">
        <form @submit.prevent="searchUsers">
          <label class="admin-search">
            <span>搜索</span>
            <input v-model="userFilters.keyword" type="search" placeholder="姓名、学号或手机号" />
          </label>
          <select v-model="userFilters.roleCode" aria-label="用户角色">
            <option value="ALL">全部角色</option>
            <option value="ADMIN">平台管理员</option>
            <option value="AUDITOR">内容审核员</option>
            <option value="SELLER">卖家</option>
            <option value="BUYER">买家</option>
          </select>
          <select v-model="userFilters.status" aria-label="账号状态">
            <option v-for="option in userStatusOptions" :key="option.id" :value="option.id">
              {{ option.label }}
            </option>
          </select>
          <button class="button button-dark button-small" type="submit">查询</button>
        </form>
        <span>共 {{ users.total }} 个账号</span>
      </div>

      <article class="admin-section-card">
        <div v-if="loadingUsers" class="admin-list-loading">
          <div v-for="index in 6" :key="index" class="shimmer"></div>
        </div>
        <div v-else-if="users.items.length" class="admin-table-wrap">
          <table class="admin-table admin-user-table">
            <thead>
              <tr>
                <th>用户</th>
                <th>角色</th>
                <th>状态</th>
                <th>信用</th>
                <th>发布</th>
                <th>注册时间</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="user in users.items" :key="user.id">
                <td>
                  <div class="admin-user-cell">
                    <span>{{ user.realName.slice(-2) }}</span>
                    <div>
                      <strong>{{ user.realName }}</strong>
                      <small>{{ user.studentNo }} · {{ user.phone }} · {{ user.campus || '未填写校区' }}</small>
                    </div>
                  </div>
                </td>
                <td>{{ user.roleName || roleNames[user.roleCode] || user.roleCode }}</td>
                <td>
                  <span class="admin-status" :class="`status-${user.status.toLowerCase()}`">
                    {{ userStatus[user.status] || user.status }}
                  </span>
                </td>
                <td><strong>{{ user.creditScore }}</strong></td>
                <td>{{ user.goodsCount }} 件</td>
                <td>{{ dateTime(user.createdAt) }}</td>
                <td>
                  <span v-if="user.id === session.user?.id" class="admin-current-user">当前账号</span>
                  <button
                    v-else
                    class="admin-action-link"
                    :class="{ danger: user.status === 'ACTIVE' }"
                    type="button"
                    @click="openUserDialog(user)"
                  >
                    {{ nextUserStatus(user).action }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div v-else class="admin-inline-empty">
          <strong>没有符合条件的用户</strong>
          <span>请调整关键词、角色或账号状态。</span>
        </div>
        <footer v-if="users.totalPages" class="admin-pagination">
          <button
            class="button button-ghost button-small"
            type="button"
            :disabled="users.page === 0"
            @click="loadUsers(users.page - 1)"
          >
            上一页
          </button>
          <span>{{ pageLabel(users) }}</span>
          <button
            class="button button-ghost button-small"
            type="button"
            :disabled="users.page + 1 >= users.totalPages"
            @click="loadUsers(users.page + 1)"
          >
            下一页
          </button>
        </footer>
      </article>
    </section>

    <section v-else-if="activeTab === 'categories'" class="admin-panel">
      <div class="admin-toolbar">
        <div class="admin-toolbar-copy">
          <strong>商品分类</strong>
          <span>停用分类后不会再出现在发布页，但历史商品仍会保留。</span>
        </div>
        <button class="button button-dark button-small" type="button" @click="openCreateCategory">
          + 新增分类
        </button>
      </div>

      <article class="admin-section-card">
        <div v-if="loadingCategories" class="admin-list-loading">
          <div v-for="index in 6" :key="index" class="shimmer"></div>
        </div>
        <div v-else-if="categories.length" class="admin-table-wrap">
          <table class="admin-table admin-category-table">
            <thead>
              <tr>
                <th>分类名称</th>
                <th>上级分类</th>
                <th>排序</th>
                <th>商品数量</th>
                <th>状态</th>
                <th>操作</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="category in categories" :key="category.id">
                <td><strong>{{ category.name }}</strong><small>#{{ category.id }}</small></td>
                <td>{{ category.parentName || '一级分类' }}</td>
                <td>{{ category.sortNo }}</td>
                <td>{{ category.goodsCount }}</td>
                <td>
                  <span class="admin-status" :class="`status-${category.status.toLowerCase()}`">
                    {{ category.status === 'ENABLED' ? '启用' : '停用' }}
                  </span>
                </td>
                <td>
                  <button class="admin-action-link" type="button" @click="openEditCategory(category)">
                    编辑
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
        </div>
        <div v-else class="admin-inline-empty">
          <strong>还没有商品分类</strong>
          <span>新增第一个分类后，卖家才能发布商品。</span>
        </div>
      </article>
    </section>

    <div v-if="goodsDialog.open" class="report-modal-backdrop" @click.self="closeGoodsDialog">
      <section class="report-modal admin-action-modal" role="dialog" aria-modal="true">
        <header class="report-modal-heading">
          <div>
            <span class="section-index">GOODS ACTION</span>
            <h2>下架商品</h2>
            <p>商品下架后，卖家会收到原因说明，本次处置会写入操作日志。</p>
          </div>
          <button class="report-modal-close" type="button" aria-label="关闭" @click="closeGoodsDialog">×</button>
        </header>
        <div class="report-target">
          <img v-if="goodsDialog.item?.imageUrl" :src="goodsDialog.item.imageUrl" :alt="goodsDialog.item.title" />
          <span v-else>物</span>
          <div>
            <strong>{{ goodsDialog.item?.title }}</strong>
            <small>卖家 {{ goodsDialog.item?.sellerName }} · {{ goodsStatus[goodsDialog.item?.status] }}</small>
          </div>
        </div>
        <label class="field">
          <span>处置原因</span>
          <textarea
            v-model="goodsDialog.reason"
            rows="4"
            maxlength="300"
            placeholder="例如：商品描述与实物严重不符，请重新核实后发布"
          ></textarea>
          <small class="field-hint">{{ goodsDialog.reason.length }} / 300</small>
        </label>
        <p v-if="goodsDialog.error" class="inline-error">{{ goodsDialog.error }}</p>
        <div class="report-modal-actions">
          <button class="button button-ghost button-small" type="button" @click="closeGoodsDialog">取消</button>
          <button
            class="button button-dark button-small"
            type="button"
            :disabled="goodsDialog.busy"
            @click="confirmGoodsAction"
          >
            {{ goodsDialog.busy ? '正在下架…' : '确认下架' }}
          </button>
        </div>
      </section>
    </div>

    <div v-if="userDialog.open" class="report-modal-backdrop" @click.self="closeUserDialog">
      <section class="report-modal admin-action-modal" role="dialog" aria-modal="true">
        <header class="report-modal-heading">
          <div>
            <span class="section-index">ACCOUNT ACTION</span>
            <h2>{{ nextUserStatus(userDialog.item || {}).action }}</h2>
            <p>{{ nextUserStatus(userDialog.item || {}).hint }}</p>
          </div>
          <button class="report-modal-close" type="button" aria-label="关闭" @click="closeUserDialog">×</button>
        </header>
        <div class="report-target">
          <span>{{ userDialog.item?.realName?.slice(-2) }}</span>
          <div>
            <strong>{{ userDialog.item?.realName }}</strong>
            <small>{{ userDialog.item?.studentNo }} · {{ userDialog.item?.roleName }}</small>
          </div>
        </div>
        <label class="field">
          <span>处置原因</span>
          <textarea
            v-model="userDialog.reason"
            rows="4"
            maxlength="300"
            placeholder="说明冻结、恢复或通过账号的原因，用户会收到这条通知"
          ></textarea>
          <small class="field-hint">{{ userDialog.reason.length }} / 300</small>
        </label>
        <p v-if="userDialog.error" class="inline-error">{{ userDialog.error }}</p>
        <div class="report-modal-actions">
          <button class="button button-ghost button-small" type="button" @click="closeUserDialog">取消</button>
          <button
            class="button button-dark button-small"
            type="button"
            :disabled="userDialog.busy"
            @click="confirmUserAction"
          >
            {{ userDialog.busy ? '正在处理…' : '确认提交' }}
          </button>
        </div>
      </section>
    </div>

    <div v-if="categoryDialog.open" class="report-modal-backdrop" @click.self="closeCategoryDialog">
      <section class="report-modal admin-action-modal admin-category-modal" role="dialog" aria-modal="true">
        <header class="report-modal-heading">
          <div>
            <span class="section-index">CATEGORY EDITOR</span>
            <h2>{{ categoryDialog.id ? '编辑分类' : '新增分类' }}</h2>
            <p>分类层级将决定发布商品时的选择范围。</p>
          </div>
          <button class="report-modal-close" type="button" aria-label="关闭" @click="closeCategoryDialog">×</button>
        </header>
        <form class="admin-category-form" @submit.prevent="saveCategory">
          <label class="field">
            <span>分类名称</span>
            <input v-model="categoryDialog.name" type="text" maxlength="50" placeholder="例如：乐器音响" />
          </label>
          <label class="field">
            <span>上级分类</span>
            <select v-model="categoryDialog.parentId">
              <option value="">无，作为一级分类</option>
              <option
                v-for="category in categories.filter((item) => item.id !== categoryDialog.id)"
                :key="category.id"
                :value="String(category.id)"
              >
                {{ category.name }}
              </option>
            </select>
          </label>
          <div class="admin-category-row">
            <label class="field">
              <span>排序号</span>
              <input v-model.number="categoryDialog.sortNo" type="number" min="0" max="9999" />
            </label>
            <label class="field">
              <span>状态</span>
              <select v-model="categoryDialog.status">
                <option value="ENABLED">启用</option>
                <option value="DISABLED">停用</option>
              </select>
            </label>
          </div>
          <p v-if="categoryDialog.error" class="inline-error">{{ categoryDialog.error }}</p>
          <div class="report-modal-actions">
            <button class="button button-ghost button-small" type="button" @click="closeCategoryDialog">取消</button>
            <button class="button button-dark button-small" type="submit" :disabled="categoryDialog.busy">
              {{ categoryDialog.busy ? '正在保存…' : '保存分类' }}
            </button>
          </div>
        </form>
      </section>
    </div>
  </div>
</template>
