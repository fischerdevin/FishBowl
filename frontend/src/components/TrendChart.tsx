import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
  type TooltipContentProps,
} from 'recharts'
import type { TrendPoint } from '../lib/api'
import { addMonths, monthName } from '../lib/dates'
import { formatMoney, formatWholeMoney } from '../lib/format'

const tick = { fill: 'var(--muted)', fontSize: 13 }

/** Running total by day of the month, against the month before. */
export function TrendChart({ month, trend }: { month: string; trend: TrendPoint[] }) {
  const current = monthName(month)
  const previous = monthName(addMonths(month, -1))
  const lastDay = trend.findLast((point) => point.current !== null)?.day

  return (
    <>
      <div className="mb-3 flex gap-5 text-sm text-muted">
        <LegendItem color="var(--fish)" label={current} />
        <LegendItem color="var(--previous)" label={previous} />
      </div>
      <div className="h-60 lg:h-80">
        <ResponsiveContainer width="100%" height="100%">
          <LineChart data={trend} margin={{ top: 8, right: 8, bottom: 0, left: 0 }} accessibilityLayer>
            <CartesianGrid vertical={false} stroke="var(--line)" />
            <XAxis
              dataKey="day"
              ticks={[1, 8, 15, 22, 29]}
              tick={tick}
              tickLine={false}
              axisLine={{ stroke: 'var(--line)' }}
            />
            <YAxis tickFormatter={formatWholeMoney} tick={tick} tickLine={false} axisLine={false} width={64} />
            <Tooltip
              cursor={{ stroke: 'var(--muted)', strokeWidth: 1 }}
              content={(props) => <TrendTooltip {...props} current={current} previous={previous} />}
            />
            <Line
              dataKey="previous"
              name={previous}
              stroke="var(--previous)"
              strokeWidth={2}
              dot={false}
              activeDot={{ r: 4, stroke: 'var(--surface)', strokeWidth: 2 }}
              isAnimationActive={false}
            />
            <Line
              dataKey="current"
              name={current}
              stroke="var(--fish)"
              strokeWidth={2}
              dot={({ cx, cy, payload }) =>
                payload.day === lastDay ? (
                  <circle key="end" cx={cx} cy={cy} r={5} fill="var(--fish)" stroke="var(--surface)" strokeWidth={2} />
                ) : (
                  <g key={payload.day} />
                )
              }
              activeDot={{ r: 4, stroke: 'var(--surface)', strokeWidth: 2 }}
              isAnimationActive={false}
            />
          </LineChart>
        </ResponsiveContainer>
      </div>
      <details className="mt-3 text-sm">
        <summary className="cursor-pointer font-medium text-water-strong">Show as a table</summary>
        <div className="mt-3 max-h-64 overflow-y-auto">
          <table className="w-full text-right tabular-nums">
            <thead className="text-muted">
              <tr>
                <th className="py-1 text-left font-medium">Through day</th>
                <th className="py-1 font-medium">{current}</th>
                <th className="py-1 font-medium">{previous}</th>
              </tr>
            </thead>
            <tbody>
              {trend.map((point) => (
                <tr key={point.day} className="border-t border-line">
                  <td className="py-1 text-left">{point.day}</td>
                  <td className="py-1">{point.current === null ? '–' : formatMoney(point.current)}</td>
                  <td className="py-1">{point.previous === null ? '–' : formatMoney(point.previous)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </>
  )
}

function LegendItem({ color, label }: { color: string; label: string }) {
  return (
    <span className="flex items-center gap-2">
      <span className="h-0.5 w-4 rounded" style={{ background: color }} />
      {label}
    </span>
  )
}

function TrendTooltip({
  active,
  payload,
  current,
  previous,
}: Pick<TooltipContentProps, 'active' | 'payload'> & { current: string; previous: string }) {
  const point = payload?.[0]?.payload as TrendPoint | undefined
  if (!active || !point) return null
  const rows = [
    { name: current, value: point.current, color: 'var(--fish)' },
    { name: previous, value: point.previous, color: 'var(--previous)' },
  ]
  return (
    <div className="rounded-lg border border-line bg-surface px-3 py-2 text-sm shadow-lg">
      <p className="mb-1 text-muted">Through day {point.day}</p>
      {rows.map(
        (row) =>
          row.value !== null && (
            <p key={row.name} className="flex items-center gap-2">
              <span className="h-0.5 w-3 rounded" style={{ background: row.color }} />
              <span className="font-semibold tabular-nums">{formatMoney(row.value)}</span>
              <span className="text-muted">{row.name}</span>
            </p>
          ),
      )}
    </div>
  )
}
