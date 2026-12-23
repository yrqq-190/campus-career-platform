<script setup lang="ts">
import { computed } from 'vue'

import { HOLLAND_DIMENSIONS } from '@/types/profile'
import type { HollandScores } from '@/types/profile'

/**
 * 霍兰德六维雷达图（MVP2-FE-3）。
 *
 * 纯 SVG 手绘，不引图表库：六边形 + 四条等距环 + 六条轴，尺寸由 size 控制。
 * 分数域固定 0–100，缺项按 0 画并在图例里标「无数据」，避免把缺项画成圆点
 * 让人误读成「这一维是满分或零分」。
 */
const props = withDefaults(
  defineProps<{
    scores: HollandScores
    size?: number
  }>(),
  { size: 300 },
)

const RINGS = [0.25, 0.5, 0.75, 1]
const LABEL_GAP = 26

const center = computed(() => props.size / 2)
const radius = computed(() => props.size / 2 - 52)

function polar(angleDeg: number, r: number): { x: number; y: number } {
  const rad = (angleDeg * Math.PI) / 180
  return {
    x: center.value + r * Math.cos(rad),
    y: center.value + r * Math.sin(rad),
  }
}

function angleOf(index: number): number {
  return -90 + index * (360 / HOLLAND_DIMENSIONS.length)
}

function clampScore(value: number | undefined): number {
  if (typeof value !== 'number' || Number.isNaN(value)) {
    return 0
  }
  return Math.min(100, Math.max(0, value))
}

function polygonPoints(r: number): string {
  return HOLLAND_DIMENSIONS.map((_, i) => {
    const p = polar(angleOf(i), r)
    return `${p.x.toFixed(1)},${p.y.toFixed(1)}`
  }).join(' ')
}

const ringPolygons = computed(() =>
  RINGS.map((ratio) => ({
    ratio,
    points: polygonPoints(radius.value * ratio),
  })),
)

const axes = computed(() =>
  HOLLAND_DIMENSIONS.map((dim, i) => {
    const outer = polar(angleOf(i), radius.value)
    return { key: dim.key, x: outer.x, y: outer.y }
  }),
)

const dataPoints = computed(() =>
  HOLLAND_DIMENSIONS.map((dim, i) => {
    const ratio = clampScore(props.scores[dim.key]) / 100
    return polar(angleOf(i), radius.value * ratio)
  }),
)

const dataPolygon = computed(() =>
  dataPoints.value.map((p) => `${p.x.toFixed(1)},${p.y.toFixed(1)}`).join(' '),
)

const labels = computed(() =>
  HOLLAND_DIMENSIONS.map((dim, i) => {
    const anchor = polar(angleOf(i), radius.value + LABEL_GAP)
    const score = props.scores[dim.key]
    return {
      key: dim.key,
      name: dim.label,
      x: anchor.x,
      y: anchor.y,
      text: typeof score === 'number' ? String(Math.round(score)) : '—',
    }
  }),
)
</script>

<template>
  <figure class="radar">
    <svg
      :viewBox="`0 0 ${size} ${size}`"
      :width="size"
      :height="size"
      role="img"
      aria-label="霍兰德六维兴趣分布"
    >
      <polygon
        v-for="ring in ringPolygons"
        :key="`ring-${ring.ratio}`"
        :points="ring.points"
        fill="none"
        stroke="#dcdfe6"
        stroke-width="1"
      />
      <line
        v-for="axis in axes"
        :key="`axis-${axis.key}`"
        :x1="center"
        :y1="center"
        :x2="axis.x"
        :y2="axis.y"
        stroke="#e4e7ed"
        stroke-width="1"
      />
      <polygon
        :points="dataPolygon"
        fill="rgba(64, 158, 255, 0.22)"
        stroke="#409eff"
        stroke-width="2"
        stroke-linejoin="round"
      />
      <circle
        v-for="(point, index) in dataPoints"
        :key="`dot-${index}`"
        :cx="point.x"
        :cy="point.y"
        r="3.5"
        fill="#409eff"
      />
      <g
        v-for="label in labels"
        :key="`label-${label.key}`"
      >
        <text
          :x="label.x"
          :y="label.y - 6"
          text-anchor="middle"
          dominant-baseline="middle"
          font-size="12"
          fill="#303133"
        >
          {{ label.key }} {{ label.name }}
        </text>
        <text
          :x="label.x"
          :y="label.y + 11"
          text-anchor="middle"
          dominant-baseline="middle"
          font-size="12"
          fill="#909399"
        >
          {{ label.text }}
        </text>
      </g>
    </svg>
    <figcaption class="radar-caption">
      分数域 0–100，显示「—」的维度表示接口未返回该维数据
    </figcaption>
  </figure>
</template>

<style scoped>
.radar {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  margin: 0;
}
.radar-caption {
  font-size: 12px;
  color: #909399;
  text-align: center;
  line-height: 1.6;
}
</style>
