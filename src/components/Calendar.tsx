import { Ionicons } from '@expo/vector-icons';
import { useMemo, useRef } from 'react';
import { PanResponder, Pressable, StyleSheet, Text, View } from 'react-native';

import { daysInMonth, toKey, weekdayMondayFirst, type DateKey } from '../data/dates';
import type { Prediction } from '../data/prediction';
import type { Entries, Flow } from '../data/types';
import { colors, font, radius, spacing } from '../theme';

interface Props {
  year: number;
  month: number; // 0-11
  today: DateKey;
  entries: Entries;
  prediction: Prediction;
  monthNames: string[];
  weekdayNames: string[];
  todayLabel: string;
  prevMonthLabel: string;
  nextMonthLabel: string;
  /** What a screen reader says for a day cell. */
  describeDay: (date: DateKey) => string;
  onChangeMonth: (delta: number) => void;
  onGoToToday: () => void;
  onPressDay: (date: DateKey) => void;
}

const SWIPE_DISTANCE = 50;

function flowColor(flow: Flow | null): string {
  if (flow === 'light') return colors.flowLight;
  if (flow === 'heavy') return colors.flowHeavy;
  return colors.flowMedium;
}

export function Calendar(props: Props) {
  const { year, month, today, entries, prediction, onPressDay } = props;

  // Keep the latest callback in a ref so the PanResponder (created once) never goes stale.
  const changeMonth = useRef(props.onChangeMonth);
  changeMonth.current = props.onChangeMonth;
  const pan = useRef(
    PanResponder.create({
      onMoveShouldSetPanResponder: (_, g) => Math.abs(g.dx) > 20 && Math.abs(g.dx) > Math.abs(g.dy) * 2,
      onPanResponderRelease: (_, g) => {
        if (g.dx <= -SWIPE_DISTANCE) changeMonth.current(1);
        else if (g.dx >= SWIPE_DISTANCE) changeMonth.current(-1);
      },
    }),
  ).current;

  const cells = useMemo(() => {
    const first = toKey(year, month, 1);
    const blanks = weekdayMondayFirst(first);
    const list: (DateKey | null)[] = Array(blanks).fill(null);
    for (let d = 1; d <= daysInMonth(year, month); d++) list.push(toKey(year, month, d));
    while (list.length % 7 !== 0) list.push(null);
    return list;
  }, [year, month]);

  const isCurrentMonth = today.startsWith(toKey(year, month, 1).slice(0, 7));

  return (
    <View {...pan.panHandlers}>
      <View style={styles.header}>
        <Pressable onPress={() => props.onChangeMonth(-1)} hitSlop={12} style={styles.arrow} accessibilityLabel={props.prevMonthLabel}>
          <Ionicons name="chevron-back" size={24} color={colors.text} />
        </Pressable>
        <Pressable onPress={props.onGoToToday} style={styles.titleWrap}>
          <Text style={styles.title}>
            {props.monthNames[month]} {year}
          </Text>
          {!isCurrentMonth && <Text style={styles.todayLink}>{props.todayLabel}</Text>}
        </Pressable>
        <Pressable onPress={() => props.onChangeMonth(1)} hitSlop={12} style={styles.arrow} accessibilityLabel={props.nextMonthLabel}>
          <Ionicons name="chevron-forward" size={24} color={colors.text} />
        </Pressable>
      </View>

      <View style={styles.row}>
        {props.weekdayNames.map((w) => (
          <Text key={w} style={styles.weekday}>
            {w}
          </Text>
        ))}
      </View>

      <View style={styles.grid}>
        {cells.map((date, i) => {
          if (!date) return <View key={`blank-${i}`} style={styles.cell} />;
          const entry = entries[date];
          const isPeriod = !!entry?.period;
          const isPredicted = prediction.predictedDays.has(date);
          const isFertile = prediction.fertileDays.has(date);
          const isOvulation = prediction.ovulationDays.has(date);
          const isToday = date === today;
          const hasDetails = !!entry && (entry.note.trim() !== '' || entry.symptoms.length > 0 || entry.moods.length > 0);
          const dayNumber = Number(date.slice(8));

          return (
            <Pressable key={date} style={styles.cell} onPress={() => onPressDay(date)} accessibilityLabel={props.describeDay(date)}>
              <View
                style={[
                  styles.circle,
                  isFertile && { backgroundColor: isOvulation ? colors.ovulation : colors.fertile },
                  isPredicted && styles.predicted,
                  isPeriod && { backgroundColor: flowColor(entry.flow) },
                  isToday && styles.today,
                ]}
              >
                <Text style={[styles.dayText, isPeriod && styles.dayTextOnPeriod, isToday && styles.dayTextToday]}>
                  {dayNumber}
                </Text>
              </View>
              <View style={[styles.dot, hasDetails && styles.dotVisible]} />
            </Pressable>
          );
        })}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  header: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', marginBottom: spacing.md },
  arrow: { padding: spacing.sm },
  titleWrap: { alignItems: 'center' },
  title: { color: colors.text, fontSize: font.title, fontWeight: '700' },
  todayLink: { color: colors.accent, fontSize: font.small, marginTop: 2 },
  row: { flexDirection: 'row' },
  weekday: { flex: 1, textAlign: 'center', color: colors.textMuted, fontSize: font.small, marginBottom: spacing.sm },
  grid: { flexDirection: 'row', flexWrap: 'wrap' },
  cell: { width: `${100 / 7}%`, alignItems: 'center', paddingVertical: 3 },
  circle: {
    width: 40,
    height: 40,
    borderRadius: radius.round,
    alignItems: 'center',
    justifyContent: 'center',
    borderWidth: 2,
    borderColor: 'transparent',
  },
  predicted: { borderColor: colors.predicted, borderStyle: 'dashed' },
  today: { borderColor: colors.today, borderStyle: 'solid' },
  dayText: { color: colors.text, fontSize: font.body },
  dayTextOnPeriod: { color: colors.onAccent, fontWeight: '700' },
  dayTextToday: { fontWeight: '700' },
  dot: { width: 5, height: 5, borderRadius: 3, marginTop: 2, backgroundColor: 'transparent' },
  dotVisible: { backgroundColor: colors.textMuted },
});
