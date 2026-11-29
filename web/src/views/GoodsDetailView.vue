<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import { dateTime, goodsStatus, money } from '../format'
import { session } from '../session'

const route = useRoute()
const router = useRouter()
const goods = ref(null)
const loading = ref(true)
const error = ref('')
const activeImage = ref(0)
const brokenImages = ref(new Set())
const buying = ref(false)
const buyError = ref('')
const remark = ref('')
const reputation = ref(null)
const reportOpen = ref(false)
const reportType = ref('虚假描述')
const reportEvidence = ref('')
const reportBusy = ref(false)
const reportError = ref('')
const reportNotice = ref('')

const reportTypes = [
  '违禁品',
  '虚假描述',
  '交易欺诈',
  '侵权盗图',
  '恶意定价',
  '其他'
]

const isOwner = computed(
  () => session.user && goods.value && session.user.id === goods.value.seller.id
)
const canBuy = computed(
  () => goods.value?.status === 'ON_SALE' && session.user && !isOwner.value
)
const canReport = computed(
  () => goods.value?.status === 'ON_SALE' && session.user && !isOwner.value
)

const currentImage = computed(() => {
  const images = goods.value?.images || []
  return images[activeImage.value] || ''
})

async function loadGoods() {
  loading.value = true
  error.value = ''
  reputation.value = null
  reportOpen.value = false
  reportNotice.value = ''
  try {
    goods.value = await api.get(`/goods/${route.params.id}`)
    activeImage.value = 0
    try {
      reputation.value = await api.get(`/evaluations/users/${goods.value.seller.id}`)
    } catch {
      reputation.value = null
    }
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    loading.value = false
  }
}

function scoreStars(score) {
  const rounded = Math.max(0, Math.min(5, Math.round(Number(score || 0))))
  return `${'★'.repeat(rounded)}${'☆'.repeat(5 - rounded)}`
}

function markBroken(url) {
  brokenImages.value = new Set([...brokenImages.value, url])
}

async function createOrder() {
  if (!session.user) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  buying.value = true
  buyError.value = ''
  try {
    const order = await api.post('/orders', {
      goodsId: goods.value.id,
      remark: remark.value
    })
    router.push({ name: 'orders', query: { created: order.id, role: 'buyer' } })
  } catch (requestError) {
    buyError.value = requestError.message
  } finally {
    buying.value = false
  }
}

function openReport() {
  if (!session.user) {
    router.push({ name: 'login', query: { redirect: route.fullPath } })
    return
  }
  reportType.value = '虚假描述'
  reportEvidence.value = ''
  reportError.value = ''
  reportOpen.value = true
}

function closeReport() {
  if (reportBusy.value) return
  reportOpen.value = false
  reportError.value = ''
}

async function submitReport() {
  if (reportEvidence.value.length > 500) {
    reportError.value = '补充说明不能超过 500 字'
    return
  }
  reportBusy.value = true
  reportError.value = ''
  try {
    const report = await api.post('/reports', {
      goodsId: goods.value.id,
      reportType: reportType.value,
      evidence: reportEvidence.value
    })
    reportOpen.value = false
    reportNotice.value = `举报已提交，编号 RPT-${String(report.id).padStart(4, '0')}。处理结果会发送到消息中心。`
  } catch (requestError) {
    reportError.value = requestError.message
  } finally {
    reportBusy.value = false
  }
}

onMounted(loadGoods)
watch(() => route.params.id, loadGoods)
</script>

<template>
  <div class="detail-page page-container">
    <div v-if="loading" class="detail-loading">
      <div class="detail-gallery-skeleton shimmer"></div>
      <div class="detail-copy-skeleton">
        <div class="skeleton-line short shimmer"></div>
        <div class="skeleton-line title shimmer"></div>
        <div class="skeleton-line shimmer"></div>
        <div class="skeleton-line shimmer"></div>
      </div>
    </div>

    <div v-else-if="error" class="state-panel error-panel page-state">
      <span class="state-symbol">!</span>
      <h3>没能打开这件商品</h3>
      <p>{{ error }}</p>
      <button class="button button-dark" type="button" @click="loadGoods">重新加载</button>
    </div>

    <template v-else-if="goods">
      <nav class="breadcrumbs">
        <RouterLink to="/">逛市场</RouterLink>
        <span>/</span>
        <span>{{ goods.categoryName }}</span>
        <span>/</span>
        <b>{{ goods.title }}</b>
      </nav>

      <section class="detail-layout">
        <div class="detail-gallery">
          <div class="main-photo" :class="{ unavailable: !currentImage || brokenImages.has(currentImage) }">
            <img
              v-if="currentImage && !brokenImages.has(currentImage)"
              :src="currentImage"
              :alt="goods.title"
              @error="markBroken(currentImage)"
            />
            <div v-else class="detail-placeholder">
              <span>{{ goods.categoryName }}</span>
              <i></i>
              <b>暂无实拍图</b>
            </div>
            <span class="photo-count" v-if="goods.images.length">
              {{ activeImage + 1 }} / {{ goods.images.length }}
            </span>
          </div>

          <div v-if="goods.images.length > 1" class="thumbnail-row">
            <button
              v-for="(image, index) in goods.images"
              :key="image"
              type="button"
              :class="{ active: activeImage === index }"
              @click="activeImage = index"
            >
              <img
                v-if="!brokenImages.has(image)"
                :src="image"
                :alt="`商品图 ${index + 1}`"
                @error="markBroken(image)"
              />
              <span v-else>图 {{ index + 1 }}</span>
            </button>
          </div>
        </div>

        <aside class="detail-info">
          <div class="detail-status-row">
            <span class="condition-badge inline">{{ goods.conditionLevel }}</span>
            <span class="detail-status" :class="`status-${goods.status.toLowerCase()}`">
              {{ goodsStatus[goods.status] || goods.status }}
            </span>
            <span>{{ goods.viewCount }} 次浏览</span>
          </div>

          <h1>{{ goods.title }}</h1>
          <div class="detail-price">{{ money(goods.price) }}</div>

          <div class="detail-facts">
            <div>
              <span>交易地点</span>
              <strong>{{ goods.campus }}</strong>
            </div>
            <div>
              <span>发布时间</span>
              <strong>{{ dateTime(goods.createdAt) }}</strong>
            </div>
            <div>
              <span>商品分类</span>
              <strong>{{ goods.categoryName }}</strong>
            </div>
          </div>

          <div class="seller-card">
            <span class="seller-avatar">{{ goods.seller.name.slice(-1) }}</span>
            <div class="seller-copy">
              <span>发布同学</span>
              <strong>{{ goods.seller.name }}</strong>
              <small>
                {{ goods.seller.campus }} · 信用分 {{ goods.seller.creditScore }}
                <template v-if="reputation"> · {{ reputation.creditLevel }}</template>
              </small>
            </div>
            <span class="verified-badge">
              <svg viewBox="0 0 24 24" aria-hidden="true">
                <path d="m6 12 4 4 8-8" />
              </svg>
              校园身份
            </span>
          </div>

          <div class="buy-box">
            <label v-if="canBuy" class="field compact-field">
              <span>给卖家留言（可选）</span>
              <input v-model="remark" maxlength="255" placeholder="例如：今晚图书馆门口可以吗？" />
            </label>
            <p v-if="buyError" class="inline-error">{{ buyError }}</p>
            <button
              v-if="!session.user"
              class="button button-dark button-wide button-tall"
              type="button"
              @click="router.push({ name: 'login', query: { redirect: route.fullPath } })"
            >
              登录后购买
            </button>
            <button
              v-else-if="isOwner"
              class="button button-muted button-wide button-tall"
              type="button"
              disabled
            >
              这是你发布的商品
            </button>
            <button
              v-else
              class="button button-dark button-wide button-tall"
              type="button"
              :disabled="!canBuy || buying"
              @click="createOrder"
            >
              {{ buying ? '正在锁定商品…' : canBuy ? '提交订单并锁定' : goodsStatus[goods.status] }}
            </button>
            <p class="buy-note">
              提交后商品将为你保留。本版本使用沙箱支付，不产生真实扣款。
            </p>
            <div v-if="canReport" class="report-entry">
              <span>发现商品信息存在问题？</span>
              <button class="text-button" type="button" @click="openReport">举报此商品</button>
            </div>
          </div>
          <div v-if="reportNotice" class="success-banner compact-banner">
            <span>✓</span>
            <div>
              <strong>举报已进入审核队列</strong>
              <p>{{ reportNotice }}</p>
            </div>
          </div>
        </aside>
      </section>

      <section class="description-section">
        <div class="description-heading">
          <span class="section-index">ABOUT THIS ITEM</span>
          <h2>商品说明</h2>
        </div>
        <div class="description-copy">
          <p v-if="goods.description">{{ goods.description }}</p>
          <p v-else class="muted-copy">卖家暂未填写详细说明，可以在提交订单时留言询问。</p>
        </div>
      </section>

      <section v-if="reputation" class="reputation-section">
        <header class="reputation-heading">
          <div>
            <span class="section-index">SELLER REPUTATION</span>
            <h2>卖家口碑</h2>
          </div>
          <div class="reputation-score">
            <strong>{{ reputation.averageScore || '—' }}</strong>
            <span>{{ scoreStars(reputation.averageScore) }}</span>
            <small>{{ reputation.evaluationCount }} 条交易评价</small>
          </div>
        </header>

        <div v-if="reputation.recentEvaluations.length" class="review-list">
          <article
            v-for="review in reputation.recentEvaluations.slice(0, 4)"
            :key="review.id"
            class="review-card"
          >
            <div class="review-meta">
              <strong>{{ review.evaluatorName }}</strong>
              <span>{{ scoreStars(review.score) }}</span>
              <time>{{ dateTime(review.createdAt) }}</time>
            </div>
            <p v-if="review.content">{{ review.content }}</p>
            <div v-if="review.tags.length" class="review-tags">
              <span v-for="tag in review.tags" :key="tag">{{ tag }}</span>
            </div>
          </article>
        </div>
        <p v-else class="reputation-empty">还没有交易评价，先完成一单再来看看吧。</p>
      </section>

      <Teleport to="body">
        <div
          v-if="reportOpen"
          class="report-modal-backdrop"
          @click.self="closeReport"
        >
          <section
            class="report-modal"
            role="dialog"
            aria-modal="true"
            aria-labelledby="report-modal-title"
          >
            <header class="report-modal-heading">
              <div>
                <span class="section-index">REPORT AN ITEM</span>
                <h2 id="report-modal-title">举报商品</h2>
                <p>请尽量提供可核实的信息，平台会尽快处理。</p>
              </div>
              <button
                class="report-modal-close"
                type="button"
                aria-label="关闭举报窗口"
                @click="closeReport"
              >
                ×
              </button>
            </header>

            <div class="report-target">
              <img v-if="goods.images?.length" :src="goods.images[0]" :alt="goods.title" />
              <span v-else>好物</span>
              <div>
                <strong>{{ goods.title }}</strong>
                <small>卖家：{{ goods.seller.name }}</small>
              </div>
            </div>

            <form class="report-form" @submit.prevent="submitReport">
              <label class="field">
                <span>举报类型</span>
                <select v-model="reportType">
                  <option v-for="type in reportTypes" :key="type" :value="type">{{ type }}</option>
                </select>
              </label>
              <label class="field">
                <span>补充说明</span>
                <textarea
                  v-model="reportEvidence"
                  rows="5"
                  maxlength="500"
                  placeholder="请说明具体问题，例如：商品图片与实物不符、疑似违禁物品等"
                ></textarea>
                <small class="field-hint">{{ reportEvidence.length }} / 500</small>
              </label>
              <p v-if="reportError" class="inline-error">{{ reportError }}</p>
              <div class="report-modal-actions">
                <button class="button button-ghost" type="button" @click="closeReport">
                  取消
                </button>
                <button class="button button-dark" type="submit" :disabled="reportBusy">
                  {{ reportBusy ? '正在提交…' : '提交举报' }}
                </button>
              </div>
            </form>
          </section>
        </div>
      </Teleport>
    </template>
  </div>
</template>
