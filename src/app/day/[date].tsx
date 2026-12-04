import { Redirect, Stack, useLocalSearchParams } from 'expo-router';
import { useEffect, useState } from 'react';
import { Alert, KeyboardAvoidingView, ScrollView, StyleSheet, Switch, Text, TextInput, View } from 'react-native';

import { TagPicker } from '../../components/TagPicker';
import { Button, Card, Chip, SectionTitle } from '../../components/ui';
import { isDateKey, parseKey, weekdayMondayFirst } from '../../data/dates';
import { useApp } from '../../data/store';
import { BUILT_IN_MOODS, BUILT_IN_SYMPTOMS, emptyEntry, type DayEntry, type Flow } from '../../data/types';
import { colors, font, radius, spacing } from '../../theme';

const FLOWS: Flow[] = ['light', 'medium', 'heavy'];

export default function DayScreen() {
  const params = useLocalSearchParams<{ date: string }>();
  const date = isDateKey(params.date) ? params.date : null;
  const { entries, settings, strings, t, tagLabel, saveEntry, clearEntry, addCustomTag } = useApp();
  const [entry, setEntry] = useState<DayEntry>(() => (date ? (entries[date] ?? emptyEntry(date)) : emptyEntry('2000-01-01')));

  // Every change is saved right away; there is no separate Save step.
  useEffect(() => {
    if (date) saveEntry(entry);
  }, [entry, date, saveEntry]);

  if (!date) {
    return <Redirect href="/" />;
  }

  const { year, month, day } = parseKey(date);
  const title = `${strings.weekdaysLong[weekdayMondayFirst(date)]}, ${day} ${strings.months[month]} ${year}`;

  const update = (patch: Partial<DayEntry>) => setEntry((e) => ({ ...e, ...patch }));
  const toggle = (field: 'symptoms' | 'moods', id: string) =>
    setEntry((e) => ({ ...e, [field]: e[field].includes(id) ? e[field].filter((x) => x !== id) : [...e[field], id] }));
  const addAndSelect = (kind: 'symptom' | 'mood', label: string) => {
    const id = addCustomTag(kind, label);
    const field = kind === 'symptom' ? 'symptoms' : 'moods';
    if (id) setEntry((e) => (e[field].includes(id) ? e : { ...e, [field]: [...e[field], id] }));
  };

  const confirmClear = () =>
    Alert.alert(t('clearDay'), t('clearDayConfirm'), [
      { text: t('cancel'), style: 'cancel' },
      {
        text: t('remove'),
        style: 'destructive',
        onPress: () => {
          setEntry(emptyEntry(date));
          clearEntry(date);
        },
      },
    ]);

  const flowLabel = { light: t('flowLight'), medium: t('flowMedium'), heavy: t('flowHeavy') };

  return (
    <KeyboardAvoidingView style={styles.screen} behavior="height">
      <Stack.Screen options={{ title }} />
      <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
        <Card>
          <SectionTitle>{t('period')}</SectionTitle>
          <View style={styles.switchRow}>
            <Text style={styles.label}>{t('hadPeriod')}</Text>
            <Switch
              value={entry.period}
              onValueChange={(on) => update({ period: on, flow: on ? (entry.flow ?? 'medium') : null })}
              trackColor={{ false: colors.border, true: colors.accent }}
              thumbColor={colors.text}
            />
          </View>
          {entry.period && (
            <>
              <Text style={[styles.label, styles.subLabel]}>{t('flow')}</Text>
              <View style={styles.row}>
                {FLOWS.map((f) => (
                  <Chip key={f} label={flowLabel[f]} selected={entry.flow === f} onPress={() => update({ flow: f })} />
                ))}
              </View>
            </>
          )}
        </Card>

        <Card>
          <SectionTitle>{t('symptoms')}</SectionTitle>
          <TagPicker
            tagIds={[...BUILT_IN_SYMPTOMS, ...settings.customSymptoms.map((c) => c.id)]}
            selected={entry.symptoms}
            labelFor={(id) => tagLabel('symptom', id)}
            onToggle={(id) => toggle('symptoms', id)}
            onAdd={(label) => addAndSelect('symptom', label)}
            addPlaceholder={t('newTagPlaceholder')}
          />
        </Card>

        <Card>
          <SectionTitle>{t('mood')}</SectionTitle>
          <TagPicker
            tagIds={[...BUILT_IN_MOODS, ...settings.customMoods.map((c) => c.id)]}
            selected={entry.moods}
            labelFor={(id) => tagLabel('mood', id)}
            onToggle={(id) => toggle('moods', id)}
            onAdd={(label) => addAndSelect('mood', label)}
            addPlaceholder={t('newTagPlaceholder')}
          />
        </Card>

        <Card>
          <SectionTitle>{t('note')}</SectionTitle>
          <TextInput
            value={entry.note}
            onChangeText={(note) => update({ note })}
            placeholder={t('notePlaceholder')}
            placeholderTextColor={colors.textMuted}
            style={styles.note}
            multiline
            textAlignVertical="top"
          />
        </Card>

        <Button label={t('clearDay')} variant="danger" onPress={confirmClear} />
      </ScrollView>
    </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
  content: { padding: spacing.lg, paddingBottom: spacing.xl * 2 },
  switchRow: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  label: { color: colors.text, fontSize: font.body },
  subLabel: { marginTop: spacing.lg, marginBottom: spacing.sm, color: colors.textMuted },
  row: { flexDirection: 'row', flexWrap: 'wrap' },
  note: {
    color: colors.text,
    fontSize: font.body,
    backgroundColor: colors.surfaceRaised,
    borderRadius: radius.md,
    padding: spacing.md,
    minHeight: 120,
  },
});
