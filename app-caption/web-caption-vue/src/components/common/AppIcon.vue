<script setup lang="ts">
const props = withDefaults(
  defineProps<{
    name: string
    size?: number
  }>(),
  { size: 16 },
)

const paths: Record<string, string[]> = {
  dashboard: [
    'M3 3h7v9H3z',
    'M14 3h7v5h-7z',
    'M14 12h7v9h-7z',
    'M3 16h7v5H3z',
  ],
  server: [
    'M4 4h16v6H4z',
    'M4 14h16v6H4z',
    'M8 7h.01',
    'M8 17h.01',
  ],
  trend: ['M3 17l6-6 4 4 8-9', 'M15 6h6v6'],
  sliders: [
    'M4 6h16',
    'M4 12h16',
    'M4 18h16',
    'M8 4v4',
    'M16 10v4',
    'M10 16v4',
  ],
  cpu: [
    'M6 6h12v12H6z',
    'M9 9h6v6H9z',
    'M9 2v4',
    'M15 2v4',
    'M9 18v4',
    'M15 18v4',
    'M2 9h4',
    'M2 15h4',
    'M18 9h4',
    'M18 15h4',
  ],
  search: ['M11 4a7 7 0 1 0 0 14 7 7 0 0 0 0-14z', 'M20 20l-4-4'],
  plus: ['M12 5v14', 'M5 12h14'],
  sun: [
    'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8z',
    'M12 2v2',
    'M12 20v2',
    'M4.93 4.93l1.42 1.42',
    'M17.65 17.65l1.42 1.42',
    'M2 12h2',
    'M20 12h2',
    'M4.93 19.07l1.42-1.42',
    'M17.65 6.35l1.42-1.42',
  ],
  moon: ['M20.5 14.5A8.5 8.5 0 0 1 9.5 3.5 8.5 8.5 0 1 0 20.5 14.5z'],
  logout: ['M10 17l5-5-5-5', 'M15 12H3', 'M21 19V5a2 2 0 0 0-2-2h-6'],
  chevronDown: ['M6 9l6 6 6-6'],
  chevronRight: ['M9 18l6-6-6-6'],
  menu: ['M4 7h16', 'M4 12h16', 'M4 17h16'],
  close: ['M6 6l12 12', 'M18 6L6 18'],
  clock: ['M12 4a8 8 0 1 0 0 16 8 8 0 0 0 0-16z', 'M12 8v5l3 2'],
  alert: ['M12 3l10 18H2L12 3z', 'M12 9v5', 'M12 17h.01'],
  archive: ['M4 7h16v13H4z', 'M3 3h18v4H3z', 'M9 12h6'],
  activity: ['M3 12h4l2-7 4 14 2-7h6'],
  arrowRight: ['M5 12h14', 'M14 7l5 5-5 5'],
  file: ['M6 3h8l4 4v14H6z', 'M14 3v5h5', 'M9 13h6', 'M9 17h6'],
  database: [
    'M4 6c0-2 16-2 16 0s-16 2-16 0z',
    'M4 6v6c0 2 16 2 16 0V6',
    'M4 12v6c0 2 16 2 16 0v-6',
  ],
}
</script>

<template>
  <svg
    :width="props.size"
    :height="props.size"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.8"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path v-for="path in paths[props.name] ?? []" :key="path" :d="path" />
  </svg>
</template>
