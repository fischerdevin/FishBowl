import { Check } from 'lucide-react'
import {
  Area,
  AreaChart,
  CartesianGrid,
  LabelList,
  Pie,
  PieChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import type { Dashboard } from '../lib/api'
import { monthAndYear, shortMonthName } from '../lib/dates'
import { formatMoney, formatWholeMoney } from '../lib/format'
import type { Slice, SliceKey } from '../lib/slices'

export function CategoryDonut({
  slices,
  total,
  selected,
  onSelect,
}: {
  slices: Slice[]
  total: number
  selected: SliceKey | undefined
  onSelect: (key: SliceKey) => void
}) {
  // The selected slice stands out by size as well as by the others fading.
  const sectors = slices.map((slice) => ({
    ...slice,
    fillOpacity: selected === undefined || slice.key === selected ? 1 : 0.35,
  }))
  return (
    <div className="@container">
      <div className="flex flex-col items-center gap-5 @min-[31rem]:flex-row">
        <div className="relative size-56 shrink-0">
          <button
            type="button"
            disabled={selected === undefined}
            onClick={() => { if (selected !== undefined) onSelect(selected) }}
            aria-label={`Total spent ${formatMoney(total)}. Show all categories`}
            title={selected === undefined ? undefined : 'Show all categories'}
            className="absolute inset-0 z-10 m-auto grid size-[62%] place-content-center rounded-full text-center enabled:cursor-pointer enabled:hover:bg-card-aqua"
          >
            <span className="text-section font-bold">{formatMoney(total)}</span>
            <span className="text-sm text-muted">Total Spent</span>
          </button>
          {/* The list offers the same choices to keyboards and screen readers. */}
          <div aria-hidden className="size-full **:outline-none [&_.recharts-sector]:cursor-pointer">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart accessibilityLayer={false}>
                <Pie
                  data={sectors}
                  dataKey="total"
                  nameKey="name"
                  innerRadius="66%"
                  outerRadius={(slice: Slice) => (selected === undefined || slice.key === selected ? 112 : 102)}
                  startAngle={90}
                  endAngle={-270}
                  stroke="var(--surface)"
                  strokeWidth={2}
                  isAnimationActive={false}
                  rootTabIndex={-1}
                  onClick={(_, index) => onSelect(slices[index]!.key)}
                />
              </PieChart>
            </ResponsiveContainer>
          </div>
        </div>
        <ul className="w-full min-w-0 flex-1">
          {slices.map((slice) => (
            <li key={slice.name}>
              <button
                type="button"
                aria-pressed={slice.key === selected}
                onClick={() => onSelect(slice.key)}
                className={`grid w-full grid-cols-[auto_1fr_auto_5.5rem] items-baseline gap-x-2.5 rounded-lg px-2 py-1.5 text-left ${
                  slice.key === selected ? 'bg-card-aqua font-semibold' : 'hover:bg-page'
                }`}
              >
                <span className="grid size-4 mt-1 place-items-center self-start">
                  {slice.key === selected ? (
                    <Check aria-hidden strokeWidth={3} className="size-4" />
                  ) : (
                    <span className="size-3 rounded-full" style={{ background: slice.fill }} />
                  )}
                </span>
                <span className="min-w-0">{slice.name}</span>
                <span className="text-muted tabular-nums">{Math.round((slice.total / total) * 100)}%</span>
                <span className="text-right font-medium tabular-nums">{formatMoney(slice.total)}</span>
                {slice.includes && (
                  <span className="col-span-3 col-start-2 text-sm font-normal text-muted">{slice.includes}</span>
                )}
              </button>
            </li>
          ))}
        </ul>
      </div>
    </div>
  )
}

const tick = { fill: 'var(--text-secondary)', fontSize: 13 }

/**
 * @param average draws a dashed line at this amount
 * @param monthLabel names a month in full, for the tooltip and screen readers
 */
export function TrendChart({ monthlyTotals, average, monthLabel = monthAndYear }: Pick<Dashboard, 'monthlyTotals'> & {
  average?: { amount: number; label: string }
  monthLabel?: (month: string) => string
}) {
  const last = monthlyTotals.length - 1
  return (
    <>
      <div className="h-60">
        <ResponsiveContainer width="100%" height="100%">
          <AreaChart data={monthlyTotals} margin={{ top: 40, right: 44, bottom: 0, left: 0 }} accessibilityLayer>
            <defs>
              <linearGradient id="trend-fill" x1="0" y1="0" x2="0" y2="1">
                <stop offset="0%" stopColor="var(--aqua)" stopOpacity={0.45} />
                <stop offset="100%" stopColor="var(--aqua)" stopOpacity={0.05} />
              </linearGradient>
            </defs>
            <CartesianGrid vertical={false} stroke="var(--border)" />
            <XAxis
              dataKey="month"
              tickFormatter={shortMonthName}
              tick={tick}
              tickLine={false}
              axisLine={{ stroke: 'var(--border)' }}
            />
            <YAxis tickFormatter={formatWholeMoney} tick={tick} tickLine={false} axisLine={false} width={64} />
            {average && (
              <ReferenceLine y={average.amount} stroke="var(--text-secondary)" strokeDasharray="5 4" />
            )}
            <Tooltip
              cursor={{ stroke: 'var(--text-secondary)', strokeWidth: 1 }}
              content={({ active, payload }) => {
                const point = payload?.[0]?.payload as Dashboard['monthlyTotals'][number] | undefined
                return active && point ? <ChartTooltip value={point.total} label={monthLabel(point.month)} /> : null
              }}
            />
            <Area
              type="monotone"
              dataKey="total"
              stroke="var(--primary)"
              strokeWidth={2.5}
              fill="url(#trend-fill)"
              dot={({ cx, cy, index }) =>
                index === last ? <circle key="end" cx={cx} cy={cy} r={5} fill="var(--primary)" /> : <g key={index} />
              }
              activeDot={{ r: 5, fill: 'var(--primary)', stroke: 'var(--surface)', strokeWidth: 2 }}
              isAnimationActive={false}
            >
              <LabelList
                dataKey="total"
                content={({ x, y, value, index }) =>
                  index === last ? (
                    <EndLabel x={Number(x)} y={Number(y)} text={formatMoney(Number(value))} />
                  ) : null
                }
              />
            </Area>
          </AreaChart>
        </ResponsiveContainer>
      </div>
      <table className="sr-only">
        <caption>Spending by month</caption>
        <tbody>
          {monthlyTotals.map(({ month, total }) => (
            <tr key={month}>
              <th scope="row">{monthLabel(month)}</th>
              <td>{formatMoney(total)}</td>
            </tr>
          ))}
          {average && (
            <tr>
              <th scope="row">{average.label}</th>
              <td>{formatMoney(average.amount)}</td>
            </tr>
          )}
        </tbody>
      </table>
    </>
  )
}

/** The latest total, in a pill above the end of the line. */
function EndLabel({ x, y, text }: { x: number; y: number; text: string }) {
  const width = text.length * 8 + 18
  return (
    <g transform={`translate(${x + 40 - width}, ${y - 38})`}>
      <rect width={width} height={26} rx={6} fill="var(--primary-hover)" />
      <text x={width / 2} y={17.5} textAnchor="middle" fill="#fff" fontSize={13} fontWeight={700}>
        {text}
      </text>
    </g>
  )
}

function ChartTooltip({ value, label }: { value: number; label: string }) {
  return (
    <div className="rounded-lg border border-line bg-surface px-3 py-2 text-sm shadow-lg">
      <p className="font-semibold tabular-nums">{formatMoney(value)}</p>
      <p className="text-muted">{label}</p>
    </div>
  )
}
