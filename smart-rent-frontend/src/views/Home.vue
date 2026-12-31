<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { listHouses, filterHouses, aiSearchHouses, listTags } from '../api'

const router = useRouter()
const houses = ref([])
const tags = ref([])
const loading = ref(false)
const nlQuery = ref('')
// AI 解析出的条件与命中标签，用于直观展示
const parsed = ref(null) // { chips: [{text, isTag}], condition }

const filters = reactive({
  rentType: null,   // null 全部 / 1 整租 / 2 合租
  roomCount: null,
  rentRange: null,  // 租金档位索引
  areaRange: null,  // 面积档位索引
  tagIds: [],
  keyword: ''
})

const rentOptions = [
  { label: '租金不限', min: null, max: null },
  { label: '1500元以下', min: null, max: 1500 },
  { label: '1500-3000元', min: 1500, max: 3000 },
  { label: '3000-5000元', min: 3000, max: 5000 },
  { label: '5000元以上', min: 5000, max: null }
]

const areaOptions = [
  { label: '面积不限', min: null },
  { label: '50㎡以下', min: null },
  { label: '50-80㎡', min: 50 },
  { label: '80-120㎡', min: 80 },
  { label: '120㎡以上', min: 120 }
]

const page = ref(1)
const pageSize = 10

const paged = computed(() => {
  const start = (page.value - 1) * pageSize
  return houses.value.slice(start, start + pageSize)
})

const total = computed(() => houses.value.length)

function resetPage() {
  page.value = 1
}

function coverImg(h) {
  if (h.images) {
    const first = h.images.split(',')[0].trim()
    if (first) return first
  }
  return ''
}

// 无图时的占位配色（按租赁方式区分）
function coverClass(h) {
  return h.rentType === 2 ? 'cover-placeholder cover-share' : 'cover-placeholder cover-whole'
}

async function load() {
  loading.value = true
  try {
    const params = {}
    if (filters.keyword) params.keyword = filters.keyword
    if (filters.tagIds.length) params.tagIds = filters.tagIds.join(',')
    if (filters.roomCount != null) params.roomCount = filters.roomCount
    if (filters.rentRange != null) {
      const r = rentOptions[filters.rentRange]
      if (r.min != null) params.minRent = r.min
      if (r.max != null) params.maxRent = r.max
    }
    if (filters.areaRange != null) {
      const a = areaOptions[filters.areaRange]
      if (a.min != null) params.minArea = a.min
    }

    const hasFilter = Object.keys(params).length > 0
    let list = hasFilter ? await filterHouses(params) : await listHouses({})
    // 租赁方式分类（整租/合租）后端未参与，前端过滤
    if (filters.rentType != null) {
      list = list.filter(h => h.rentType === filters.rentType)
    }
    houses.value = list
  } finally {
    loading.value = false
  }
}

async function nlSearch() {
  const keyword = nlQuery.value.trim()
  if (!keyword) { load(); return }
  loading.value = true
  try {
    // AI 解析：结构化条件 + 命中的预设标签 + 筛选结果
    const result = await aiSearchHouses(keyword)
    const fc = result.condition || {}
    const matchedTags = result.tags || []

    // 生成直观的解析条件标注
    const chips = []
    if (fc.roomCount != null) chips.push({ text: fc.roomCount + '室', isTag: false })
    if (fc.minRent != null && fc.maxRent != null) chips.push({ text: '租金 ' + fc.minRent + '-' + fc.maxRent + '元', isTag: false })
    else if (fc.maxRent != null) chips.push({ text: '租金≤' + fc.maxRent + '元', isTag: false })
    else if (fc.minRent != null) chips.push({ text: '租金≥' + fc.minRent + '元', isTag: false })
    if (fc.minArea != null) chips.push({ text: '面积≥' + fc.minArea + '㎡', isTag: false })
    for (const t of matchedTags) chips.push({ text: t.name, isTag: true })
    if (chips.length === 0 && fc.keyword) chips.push({ text: '关键词：' + fc.keyword, isTag: false })
    parsed.value = { chips, condition: fc }

    // 把解析出的条件同步到筛选控件上，让筛选栏自动标记
    filters.roomCount = fc.roomCount ?? null
    filters.tagIds = fc.tagIds ? [...fc.tagIds] : []
    filters.keyword = fc.keyword || ''
    filters.rentRange = matchRentRange(fc.minRent, fc.maxRent)
    filters.areaRange = matchAreaRange(fc.minArea)

    houses.value = result.houses || []
    resetPage()
  } finally {
    loading.value = false
  }
}

// 把解析出的租金区间映射到筛选栏的档位（能对上就标记，对不上只显示标注）
function matchRentRange(min, max) {
  if (min == null && max == null) return null
  const nMin = min == null ? null : Number(min)
  const nMax = max == null ? null : Number(max)
  // 精确匹配区间档位（如 1500-3000 → 档2）
  for (let i = 1; i < rentOptions.length - 1; i++) {
    const o = rentOptions[i]
    if (o.min != null && o.max != null && nMin === o.min && nMax === o.max) return i
  }
  // 只有上限：≤1500 → 档1，≤3000 → 档2，≤5000 → 档3
  if (nMin == null && nMax != null) {
    if (nMax <= 1500) return 1
    if (nMax <= 3000) return 2
    if (nMax <= 5000) return 3
  }
  // 只有下限：≥5000 → 档4
  if (nMin != null && nMax == null && nMin >= 5000) return 4
  return null
}

function matchAreaRange(minArea) {
  if (minArea == null) return null
  if (Number(minArea) >= 120) return 4
  if (Number(minArea) >= 80) return 3
  if (Number(minArea) >= 50) return 2
  return 1
}

function pickType(t) {
  filters.rentType = t
  resetPage()
  load()
}

function pickRoom(n) {
  filters.roomCount = n
  resetPage()
  load()
}

function clearAll() {
  filters.rentType = null
  filters.roomCount = null
  filters.rentRange = null
  filters.areaRange = null
  filters.tagIds = []
  filters.keyword = ''
  nlQuery.value = ''
  parsed.value = null
  resetPage()
  load()
}

onMounted(async () => {
  tags.value = await listTags()
  load()
})
</script>

<template>
  <div class="page home">
    <!-- 搜索区（AI 解析找房） -->
    <div class="wn-card search-box">
      <div class="search-row">
        <input
          v-model="nlQuery"
          class="search-input"
          placeholder="用一句话描述需求，AI 解析为筛选条件和标签，如：近地铁的两居室 4000以内"
          @keyup.enter="nlSearch"
        />
        <button class="search-btn" @click="nlSearch">AI 找房</button>
      </div>
      <!-- 解析出的条件与标签直观标注 -->
      <div v-if="parsed && parsed.chips.length" class="parse-row">
        <span class="parse-label">AI 解析：</span>
        <span v-for="(c, i) in parsed.chips" :key="i" class="parse-chip" :class="{ 'parse-tag': c.isTag }">
          {{ c.isTag ? '🏷 ' : '' }}{{ c.text }}
        </span>
        <a class="parse-clear" @click="clearAll">清除</a>
      </div>
      <div v-else class="mode-row">
        <span class="mode-tip">AI 把描述解析为预设标签和筛选条件，结果由数据库筛选</span>
      </div>
    </div>

    <!-- 分类导航 -->
    <div class="wn-card cat-bar">
      <span class="cat-label">类型：</span>
      <a class="cat-item" :class="{ on: filters.rentType === null }" @click="pickType(null)">全部</a>
      <a class="cat-item" :class="{ on: filters.rentType === 1 }" @click="pickType(1)">整租</a>
      <a class="cat-item" :class="{ on: filters.rentType === 2 }" @click="pickType(2)">合租</a>
      <span class="cat-sep"></span>
      <span class="cat-label">居室：</span>
      <a
        v-for="n in [1, 2, 3, 4, 5]"
        :key="n"
        class="cat-item"
        :class="{ on: filters.roomCount === n }"
        @click="pickRoom(filters.roomCount === n ? null : n)"
      >{{ n }}室</a>
    </div>

    <!-- 筛选栏 -->
    <div class="wn-card filter-bar">
      <div class="filter-row">
        <el-select v-model="filters.rentRange" placeholder="租金" clearable style="width:130px" @change="resetPage">
          <el-option v-for="(o, i) in rentOptions" :key="i" :label="o.label" :value="i" />
        </el-select>
        <el-select v-model="filters.areaRange" placeholder="面积" clearable style="width:120px" @change="resetPage">
          <el-option v-for="(o, i) in areaOptions" :key="i" :label="o.label" :value="i" />
        </el-select>
        <el-select v-model="filters.tagIds" multiple collapse-tags placeholder="特色标签" clearable style="width:220px" @change="resetPage">
          <el-option v-for="t in tags" :key="t.id" :label="t.name" :value="t.id" />
        </el-select>
        <el-input v-model="filters.keyword" placeholder="小区 / 商圈 / 关键词" clearable style="width:180px" @keyup.enter="load" />
        <el-button type="primary" @click="load">筛选</el-button>
        <el-button @click="clearAll">清空</el-button>
      </div>
    </div>

    <!-- 房源列表 -->
    <div v-loading="loading" class="house-list">
      <div v-for="h in paged" :key="h.id" class="wn-card house-item" @click="router.push('/house/' + h.id)">
        <div class="house-cover">
          <img v-if="coverImg(h)" :src="coverImg(h)" class="cover-img" alt="" />
          <div v-else :class="coverClass(h)">房</div>
        </div>
        <div class="house-info">
          <h3 class="house-title">{{ h.title }}</h3>
          <div class="house-meta">
            {{ h.roomCount }}室{{ h.hallCount }}厅 · {{ h.area }}㎡ · {{ h.orientation || '朝向待定' }} · 共{{ h.totalFloor || '?' }}层
          </div>
          <div class="house-addr">{{ h.address || '地址待补充' }}</div>
          <div class="house-tags">
            <span v-for="t in (h.tags || [])" :key="t.id" class="tag-chip">{{ t.name }}</span>
            <span class="tag-chip tag-type">{{ h.rentType === 2 ? '合租' : '整租' }}</span>
          </div>
          <div class="house-landlord">房东：{{ h.landlordName || '—' }}</div>
        </div>
        <div class="house-price">
          <span class="price-num">{{ h.rent }}</span>
          <span class="price-unit">元/月</span>
        </div>
      </div>
      <el-empty v-if="!loading && !houses.length" description="暂无房源" />
    </div>

    <!-- 分页 -->
    <div v-if="total > pageSize" class="pager">
      <el-pagination
        v-model:current-page="page"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next, total"
        background
      />
    </div>
  </div>
</template>

<style scoped>
.home { display: flex; flex-direction: column; gap: 12px; }

/* 搜索区 */
.search-box { padding: 20px 24px; }
.search-row { display: flex; gap: 12px; }
.search-input {
  flex: 1;
  height: 46px;
  border: 2px solid var(--brand-orange);
  border-radius: 6px;
  padding: 0 16px;
  font-size: 15px;
  outline: none;
}
.search-btn {
  width: 110px;
  height: 46px;
  background: var(--brand-orange);
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 17px;
  cursor: pointer;
}
.search-btn:hover { background: #e8521a; }

.mode-row { display: flex; align-items: center; gap: 4px; margin-top: 10px; }
.mode-item {
  padding: 4px 12px;
  font-size: 13px;
  color: #666;
  border-radius: 999px;
  cursor: pointer;
}
.mode-item:hover { color: var(--brand-orange); }
.mode-item.on { background: #fff3ec; color: var(--brand-orange); font-weight: 600; }
.mode-tip { margin-left: 8px; color: #bbb; font-size: 12px; }


/* 分类栏 */
.cat-bar { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; padding: 10px 16px; }
.cat-label { color: #999; font-size: 14px; }
.cat-item {
  padding: 5px 14px;
  color: #333;
  font-size: 14px;
  border-radius: 4px;
  cursor: pointer;
}
.cat-item:hover { color: var(--brand-orange); }
.cat-item.on { background: var(--brand-orange); color: #fff; }
.cat-sep { width: 1px; height: 16px; background: #e5e5e5; margin: 0 8px; }

/* 筛选栏 */
.filter-bar { padding: 12px 16px; }
.filter-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }

/* 房源列表 */
.house-list { min-height: 200px; }
.house-item {
  display: flex;
  gap: 16px;
  margin-bottom: 12px;
  cursor: pointer;
  transition: box-shadow 0.15s;
  position: relative;
}
.house-item:hover { box-shadow: 0 3px 12px rgba(0, 0, 0, 0.08); }

.house-cover { width: 200px; height: 140px; flex-shrink: 0; border-radius: 6px; overflow: hidden; }
.cover-img { width: 100%; height: 100%; object-fit: cover; }
.cover-placeholder {
  width: 100%;
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 40px;
  color: #fff;
}
.cover-whole { background: linear-gradient(135deg, #ff9a56, #ff6428); }
.cover-share { background: linear-gradient(135deg, #56c0ff, #2f86e8); }

.house-info { flex: 1; min-width: 0; padding: 6px 0; }
.house-title { margin: 0 0 8px; font-size: 17px; color: #333; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.house-meta { color: #666; font-size: 13px; margin-bottom: 6px; }
.house-addr { color: #999; font-size: 12px; margin-bottom: 8px; }
.house-tags { margin-bottom: 8px; }
.tag-chip {
  display: inline-block;
  font-size: 12px;
  color: #666;
  background: #f5f5f5;
  border-radius: 3px;
  padding: 2px 6px;
  margin-right: 6px;
}
.tag-type { color: var(--brand-orange); background: #fff3ec; }
.house-landlord { color: #999; font-size: 12px; }

.house-price { flex-shrink: 0; display: flex; align-items: baseline; padding: 6px 4px 0 0; }
.price-num { color: var(--price-color); font-size: 24px; font-weight: 700; }
.price-unit { color: var(--price-color); font-size: 13px; margin-left: 3px; }

.pager { display: flex; justify-content: center; padding: 8px 0 20px; }
</style>
