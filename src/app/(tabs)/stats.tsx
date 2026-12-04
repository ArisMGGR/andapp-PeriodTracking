import { useMemo } from 'react';
import { ScrollView, StyleSheet, Text, View } from 'react-native';

import { Card, SectionTitle } from '../../components/ui';
import { parseKey, type DateKey } from '../../data/dates';
import { useApp } from '../../data/store';
import { countKey } from '../../i18n/strings';
import { colors, font, radius, spacing } from '../../theme';

const HISTORY_ROWS = 12;
const TOP_SYMPTOMS = 5;

export default function StatsScreen() {
  const { prediction, entries, strings, t, tagLabel } = useApp();
  const { periods, cycleLengths, avgCycle, avgPeriod, nextStart, usingDefaults } = prediction;

  const formatDate = (key: DateKey) => {
    const { day, month, year } = parseKey(key);
    return `${day} ${strings.months[month]} ${year}`;
  };

  // Newest first; cycleLengths[i - 1] is the cycle that ended when periods[i] started.
  const history = periods
    .map((p, i) => ({ period: p, cycleBefore: i > 0 ? cycleLengths[i - 1] : null }))
    .slice(1)
    .reverse()
    .slice(0, HISTORY_ROWS);
  const longestCycle = Math.max(1, ...history.map((h) => h.cycleBefore ?? 0));

  const topSymptoms = useMemo(() => {
    const counts = new Map<string, number>();
    for (const e of Object.values(entries)) for (const s of e.symptoms) counts.set(s, (counts.get(s) ?? 0) + 1);
    return [...counts.entries()].sort((a, b) => b[1] - a[1]).slice(0, TOP_SYMPTOMS);
  }, [entries]);

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content}>
      <View style={styles.tiles}>
        <Tile label={t('nextPeriod')} value={nextStart ? formatDate(nextStart) : '—'} wide />
        <Tile label={t('avgCycle')} value={t(countKey(avgCycle, 'dayOne', 'days'), { n: avgCycle })} />
        <Tile label={t('avgPeriod')} value={t(countKey(avgPeriod, 'dayOne', 'days'), { n: avgPeriod })} />
        <Tile label={t('cyclesLogged')} value={String(periods.length)} />
      </View>
      {usingDefaults && <Text style={styles.note}>{t('defaultsNote')}</Text>}

      <Card>
        <SectionTitle>{t('history')}</SectionTitle>
        {history.length === 0 ? (
          <Text style={styles.muted}>{t('historyEmpty')}</Text>
        ) : (
          history.map(({ period, cycleBefore }) => (
            <View key={period.start} style={styles.historyRow}>
              <Text style={styles.historyDate}>{t('started', { date: formatDate(period.start) })}</Text>
              <View style={styles.barTrack}>
                <View style={[styles.bar, { width: `${((cycleBefore ?? 0) / longestCycle) * 100}%` }]} />
              </View>
              <Text style={styles.muted}>
                {t(countKey(cycleBefore ?? 0, 'cycleLengthOne', 'cycleLength'), { n: cycleBefore ?? 0 })} ·{' '}
                {t(countKey(period.length, 'periodLengthOne', 'periodLength'), { n: period.length })}
              </Text>
            </View>
          ))
        )}
      </Card>

      <Card>
        <SectionTitle>{t('topSymptoms')}</SectionTitle>
        {topSymptoms.length === 0 ? (
          <Text style={styles.muted}>{t('noneYet')}</Text>
        ) : (
          topSymptoms.map(([id, count]) => (
            <View key={id} style={styles.symptomRow}>
              <Text style={styles.text}>{tagLabel('symptom', id)}</Text>
              <Text style={styles.count}>{count}</Text>
            </View>
          ))
        )}
      </Card>

      <Text style={styles.note}>{t('disclaimer')}</Text>
    </ScrollView>
  );
}

function Tile({ label, value, wide }: { label: string; value: string; wide?: boolean }) {
  return (
    <View style={[styles.tile, wide && styles.tileWide]}>
      <Text style={styles.tileLabel}>{label}</Text>
      <Text style={[styles.tileValue, wide && styles.tileValueWide]}>{value}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
  content: { padding: spacing.lg },
  tiles: { flexDirection: 'row', flexWrap: 'wrap', justifyContent: 'space-between' },
  tile: {
    width: '31%',
    backgroundColor: colors.surface,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.border,
    padding: spacing.md,
    marginBottom: spacing.md,
  },
  tileWide: { width: '100%', borderColor: colors.accent },
  tileLabel: { color: colors.textMuted, fontSize: font.small, marginBottom: spacing.xs },
  tileValue: { color: colors.text, fontSize: font.title, fontWeight: '700' },
  tileValueWide: { fontSize: font.heading, color: colors.text },
  note: { color: colors.textMuted, fontSize: font.small, marginBottom: spacing.lg, textAlign: 'center' },
  muted: { color: colors.textMuted, fontSize: font.small },
  text: { color: colors.text, fontSize: font.body },
  historyRow: { marginBottom: spacing.md },
  historyDate: { color: colors.text, fontSize: font.body, marginBottom: spacing.xs },
  barTrack: { height: 8, backgroundColor: colors.surfaceRaised, borderRadius: radius.round, marginBottom: spacing.xs, overflow: 'hidden' },
  bar: { height: 8, backgroundColor: colors.accent, borderRadius: radius.round },
  symptomRow: { flexDirection: 'row', justifyContent: 'space-between', paddingVertical: spacing.xs },
  count: { color: colors.accent, fontSize: font.body, fontWeight: '700' },
});
