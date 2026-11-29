<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { api } from '../api'
import { dateTime, goodsStatus } from '../format'

const filters = [
  { id: 'PENDING', label: '待处理' },
  { id: 'PASSED', label: '已通过' },
  { id: 'REJECTED', label: '未通过' },
  { id: 'ALL', label: '全部' }
]

const reportStatus = {
  PENDING: '待审核',
  PASSED: '审核成立',
  REJECTED: '审核不成立'
}

const filter = ref('PENDING')
const queue = ref({
  items: [],
  pendingCount: 0,
  highPriorityCount: 0,
  todayPassedCount: 0,
  todayRejectedCount: 0
})
const selected = ref(null)
const decision = ref('PASSED')
const resolution = ref('')
const loading = ref(true)
const reviewing = ref(false)
const error = ref('')
const reviewError = ref('')
const notice = ref('')

const reports = computed(() => queue.value.items || [])
const selectedId = computed(() => selected.value?.id)

async function loadReports(silent = false) {
  if (!silent) loading.value = true
  error.value = ''
  try {
    const result = await api.get(`/admin/reports?status=${filter.value}`)
    queue.value = result
    if (selected.value) {
      const refreshed = result.items.find((item) => item.id === selected.value.id)
      selected.value = refreshed || (filter.value === 'ALL' ? selected.value : null)
    }
    if (!selected.value && result.items.length) {
      selectReport(result.items[0])
    }
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    if (!silent) loading.value = false
  }
}

function selectReport(report) {
  selected.value = report
  decision.value = 'PASSED'
  resolution.value = ''
  reviewError.value = ''
  notice.value = ''
}

async function reviewReport() {
  if (!selected.value || selected.value.status !== 'PENDING') return
  if (resolution.value.trim().length < 4) {
    reviewError.value = '请填写至少 4 个字的处理说明'
    return
  }

  reviewing.value = true
  reviewError.value = ''
  notice.value = ''
  try {
    const updated = await api.post(`/admin/reports/${selected.value.id}/review`, {
      decision: decision.value,
      resolution: resolution.value
    })
    const resultMessage =
      decision.value === 'PASSED'
        ? `举报 RPT-${String(updated.id).padStart(4, '0')} 审核成立，商品已下架。`
        : `举报 RPT-${String(updated.id).padStart(4, '0')} 审核不成立，商品保持原状态。`
    resolution.value = ''
    await loadReports(true)
    notice.value = resultMessage
    if (filter.value === 'PENDING') {
      selected.value = reports.value[0] || null
    } else {
      selected.value = reports.value.find((item) => item.id === updated.id) || updated
    }
  } catch (requestError) {
    reviewError.value = requestError.message
  } finally {
    reviewing.value = false
  }
}

function imageFor(report) {
  return report.goodsImage || ''
}

onMounted(loadReports)
watch(filter, () => {
  selected.value = null
  notice.value = ''
  loadReports()
})
</script>

<template>
  <div class="admin-reports-page page-container">
    <header class="page-heading admin-heading">
      <div>
        <span class="section-index">TRUST &amp; SAFETY</span>
        <h1>举报审核台</h1>
        <p>核实商品问题，保护交易双方，并让每次处置都有据可查。</p>
      </div>
      <span class="moderator-badge">内容审核工作区</span>
    </header>

    <section class="moderation-stats" aria-label="举报统计">
      <article>
        <span>待处理举报</span>
        <strong>{{ queue.pendingCount }}</strong>
        <small>需要审核员跟进</small>
      </article>
      <article :class="{ urgent: queue.highPriorityCount > 0 }">
        <span>高优先级</span>
        <strong>{{ queue.highPriorityCount }}</strong>
        <small>同一商品已有 3 人举报</small>
      </article>
      <article>
        <span>今日通过</span>
        <strong>{{ queue.todayPassedCount }}</strong>
        <small>审核成立并完成处置</small>
      </article>
      <article>
        <span>今日驳回</span>
        <strong>{{ queue.todayRejectedCount }}</strong>
        <small>证据不足或举报不成立</small>
      </article>
    </section>

    <div class="moderation-toolbar">
      <div class="message-tabs report-filter-tabs" role="tablist" aria-label="举报状态">
        <button
          v-for="item in filters"
          :key="item.id"
          type="button"
          role="tab"
          :aria-selected="filter === item.id"
          :class="{ active: filter === item.id }"
          @click="filter = item.id"
        >
          {{ item.label }}
          <span v-if="item.id === 'PENDING' && queue.pendingCount" class="message-tab-count">
            {{ queue.pendingCount }}
          </span>
        </button>
      </div>
      <button class="button button-ghost button-small" type="button" @click="loadReports()">
        刷新
      </button>
    </div>

    <div v-if="notice" class="success-banner moderation-notice">
      <span>✓</span>
      <div>
        <strong>处置已完成</strong>
        <p>{{ notice }} 操作日志和系统通知已经同步生成。</p>
      </div>
    </div>
    <div v-if="error" class="form-message wide" role="alert">{{ error }}</div>

    <div v-if="loading" class="moderation-layout">
      <div class="report-skeleton-list">
        <div v-for="index in 4" :key="index" class="report-skeleton shimmer"></div>
      </div>
      <div class="report-detail-skeleton shimmer"></div>
    </div>

    <section v-else-if="reports.length === 0" class="state-panel moderation-empty">
      <span class="state-symbol">✓</span>
      <h3>{{ filter === 'PENDING' ? '待处理举报已经清空' : '这个分类暂时没有记录' }}</h3>
      <p>{{ filter === 'PENDING' ? '新的举报进入队列后会显示在这里。' : '可以切换分类查看其他处置记录。' }}</p>
    </section>

    <div v-else class="moderation-layout">
      <aside class="report-queue-panel">
        <div class="conversation-panel-heading">
          <span>举报队列</span>
          <small>{{ reports.length }} 条</small>
        </div>
        <div class="report-queue-list">
          <button
            v-for="report in reports"
            :key="report.id"
            type="button"
            class="report-queue-item"
            :class="{
              active: report.id === selectedId,
              urgent: report.priority === 2 && report.status === 'PENDING'
            }"
            @click="selectReport(report)"
          >
            <span class="report-thumb">
              <img v-if="imageFor(report)" :src="imageFor(report)" :alt="report.goodsTitle" />
              <template v-else>!</template>
            </span>
            <span class="report-queue-copy">
              <span class="report-queue-topline">
                <b>RPT-{{ String(report.id).padStart(4, '0') }}</b>
                <i v-if="report.priority === 2 && report.status === 'PENDING'">高优先</i>
                <i v-else :class="`status-${report.status.toLowerCase()}`">
                  {{ reportStatus[report.status] }}
                </i>
              </span>
              <strong>{{ report.goodsTitle }}</strong>
              <small>{{ report.reportType }} · {{ dateTime(report.createdAt) }}</small>
            </span>
          </button>
        </div>
      </aside>

      <article v-if="selected" class="report-detail-card">
        <header class="report-detail-heading">
          <div>
            <span class="section-index">REPORT RPT-{{ String(selected.id).padStart(4, '0') }}</span>
            <h2>{{ selected.goodsTitle }}</h2>
          </div>
          <span class="moderation-status" :class="`status-${selected.status.toLowerCase()}`">
            {{ reportStatus[selected.status] }}
          </span>
        </header>

        <RouterLink :to="`/goods/${selected.goodsId}`" class="report-goods-card">
          <span class="report-goods-image">
            <img v-if="selected.goodsImage" :src="selected.goodsImage" :alt="selected.goodsTitle" />
            <template v-else>好物</template>
          </span>
          <div>
            <strong>{{ selected.goodsTitle }}</strong>
            <small>
              卖家 {{ selected.sellerName }} · 商品当前为
              {{ goodsStatus[selected.goodsStatus] || selected.goodsStatus }}
            </small>
          </div>
          <span>查看商品 ↗</span>
        </RouterLink>

        <dl class="report-facts">
          <div>
            <dt>举报人</dt>
            <dd>{{ selected.reporterName }}</dd>
          </div>
          <div>
            <dt>举报类型</dt>
            <dd>{{ selected.reportType }}</dd>
          </div>
          <div>
            <dt>提交时间</dt>
            <dd>{{ dateTime(selected.createdAt) }}</dd>
          </div>
          <div>
            <dt>优先级</dt>
            <dd>{{ selected.priority === 2 ? '高优先级' : '普通' }}</dd>
          </div>
        </dl>

        <section class="report-evidence-box">
          <span>举报说明</span>
          <p>{{ selected.evidence || '举报人未填写补充说明。' }}</p>
        </section>

        <form
          v-if="selected.status === 'PENDING'"
          class="review-form"
          @submit.prevent="reviewReport"
        >
          <div class="review-form-heading">
            <span class="section-index">MAKE A DECISION</span>
            <h3>审核处置</h3>
          </div>
          <div class="decision-grid">
            <label :class="{ selected: decision === 'PASSED' }">
              <input v-model="decision" type="radio" value="PASSED" />
              <span class="decision-mark">下架</span>
              <strong>举报成立</strong>
              <small>立即将商品下架，并通知举报人和卖家。</small>
            </label>
            <label :class="{ selected: decision === 'REJECTED' }">
              <input v-model="decision" type="radio" value="REJECTED" />
              <span class="decision-mark keep">保留</span>
              <strong>举报不成立</strong>
              <small>保留商品当前状态，并通知举报人结果。</small>
            </label>
          </div>
          <label class="field">
            <span>处理说明</span>
            <textarea
              v-model="resolution"
              rows="4"
              maxlength="400"
              placeholder="说明核实到的证据与处置依据，举报人会收到此说明"
            ></textarea>
            <small class="field-hint">{{ resolution.length }} / 400</small>
          </label>
          <p v-if="reviewError" class="inline-error">{{ reviewError }}</p>
          <button class="button button-dark" type="submit" :disabled="reviewing">
            {{ reviewing ? '正在处置…' : '确认并提交处置' }}
          </button>
        </form>

        <section v-else class="review-result">
          <span class="section-index">AUDIT RESULT</span>
          <h3>{{ reportStatus[selected.status] }}</h3>
          <p>{{ selected.resolution || '该记录没有可显示的处理说明。' }}</p>
          <dl>
            <div>
              <dt>处理人</dt>
              <dd>{{ selected.handledByName || '平台审核员' }}</dd>
            </div>
            <div>
              <dt>处理时间</dt>
              <dd>{{ dateTime(selected.handledAt) }}</dd>
            </div>
          </dl>
        </section>
      </article>
    </div>
  </div>
</template>
