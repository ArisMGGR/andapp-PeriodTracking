import { router } from 'expo-router';
import { useState } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';

import { Calendar } from '../../components/Calendar';
import { Card } from '../../components/ui';
import { addDays, diffDays, parseKey, weekdayMondayFirst, type DateKey } from '../../data/dates';
import { useApp } from '../../data/store';
import { countKey } from '../../i18n/strings';
import { colors, font, radius, spacing } from '../../theme';

function useStatusText(): string {
  const { prediction, today, t } = useApp();
  const { periods, nextStart, avgCycle } = prediction;
  const last = periods[periods.length - 1];
  if (last && diffDays(last.start, today) >= 0 && diffDays(last.end, today) <= 0) {
    return t('periodDay', { n: diffDays(last.start, today) + 1 });
  }
  if (!last || !nextStart) return t('noData');
  const lateBy = diffDays(addDays(last.start, avgCycle), today);
  if (lateBy > 0) return t(countKey(lateBy, 'periodLateOne', 'periodLate'), { n: lateBy });
  const daysLeft = diffDays(today, nextStart);
  if (daysLeft === 0) return t('nextPeriodToday');
  if (daysLeft === 1) return t('nextPeriodTomorrow');
  return t('nextPeriodIn', { n: daysLeft });
}

export default function CalendarScreen() {
  const { today, entries, prediction, strings, t } = useApp();
  const start = parseKey(today);
  const [view, setView] = useState({ year: start.year, month: start.month });
  const status = useStatusText();

  // Screen-reader label: the full date, then what the calendar shows for that day.
  const describeDay = (date: DateKey) => {
    const { year, month, day } = parseKey(date);
    const parts = [`${strings.weekdaysLong[weekdayMondayFirst(date)]}, ${day} ${strings.months[month]} ${year}`];
    const entry = entries[date];
    const flowLabel = { light: t('flowLight'), medium: t('flowMedium'), heavy: t('flowHeavy') };
    if (entry?.period) parts.push(`${t('legendPeriod')} (${flowLabel[entry.flow ?? 'medium']})`);
    else if (prediction.predictedDays.has(date)) parts.push(t('legendPredicted'));
    if (prediction.fertileDays.has(date)) parts.push(t('legendFertile'));
    if (entry && (entry.note.trim() !== '' || entry.symptoms.length > 0 || entry.moods.length > 0)) parts.push(t('legendNote'));
    return parts.join(', ');
  };

  const changeMonth = (delta: number) =>
    setView((v) => {
      const m = v.month + delta;
      return { year: v.year + Math.floor(m / 12), month: ((m % 12) + 12) % 12 };
    });

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content}>
      <View style={styles.status}>
        <Text style={styles.statusText}>{status}</Text>
      </View>

      <Card>
        <Calendar
          year={view.year}
          month={view.month}
          today={today}
          entries={entries}
          prediction={prediction}
          monthNames={strings.months}
          weekdayNames={strings.weekdaysShort}
          todayLabel={t('today')}
          prevMonthLabel={t('prevMonth')}
          nextMonthLabel={t('nextMonth')}
          describeDay={describeDay}
          onChangeMonth={changeMonth}
          onGoToToday={() => setView({ year: parseKey(today).year, month: parseKey(today).month })}
          onPressDay={(date) => router.push({ pathname: '/day/[date]', params: { date } })}
        />
      </Card>

      <View style={styles.legend}>
        <LegendItem label={t('legendPeriod')} swatch={{ backgroundColor: colors.flowMedium }} />
        <LegendItem label={t('legendPredicted')} swatch={{ borderWidth: 2, borderColor: colors.predicted, borderStyle: 'dashed' }} />
        <LegendItem label={t('legendFertile')} swatch={{ backgroundColor: colors.fertile }} />
        <LegendItem label={t('legendNote')} swatch={{ width: 6, height: 6, backgroundColor: colors.textMuted }} />
      </View>
      <Text style={styles.hint}>{t('tapToEdit')}</Text>
    </ScrollView>
  );
}

function LegendItem({ label, swatch }: { label: string; swatch: object }) {
  return (
    <View style={styles.legendItem}>
      <View style={[styles.swatch, swatch]} />
      <Text style={styles.legendText}>{label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
  content: { padding: spacing.lg },
  status: {
    backgroundColor: colors.accent,
    borderRadius: radius.lg,
    paddingVertical: spacing.lg,
    paddingHorizontal: spacing.lg,
    marginBottom: spacing.lg,
  },
  statusText: { color: colors.onAccent, fontSize: font.title, fontWeight: '700', textAlign: 'center' },
  legend: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'center' },
  legendItem: { flexDirection: 'row', alignItems: 'center', marginHorizontal: spacing.sm, marginBottom: spacing.sm },
  swatch: { width: 14, height: 14, borderRadius: radius.round, marginRight: spacing.xs },
  legendText: { color: colors.textMuted, fontSize: font.small },
  hint: { color: colors.textMuted, fontSize: font.small, textAlign: 'center', marginTop: spacing.sm },
});
