/** @type {import('tailwindcss').Config} */
export default {
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: { extend: {
    colors: { ink: 'var(--bg)', panel: 'var(--card)', fg: 'var(--fg)', neon: 'var(--neon)', alarm: 'var(--alarm)', muted: 'var(--muted)', line: 'var(--line)' },
    fontFamily: { mono: ['"JetBrains Mono"', 'ui-monospace', 'monospace'], sans: ['"Noto Sans SC"', '"PingFang SC"', 'system-ui', 'sans-serif'] },
    borderRadius: { DEFAULT: '4px' },
  } },
  plugins: [],
}
