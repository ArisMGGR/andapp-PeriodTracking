import { Ionicons } from '@expo/vector-icons';
import { useState } from 'react';
import { Alert, Pressable, ScrollView, StyleSheet, Switch, Text, View } from 'react-native';

import { TagPicker } from '../../components/TagPicker';
import { Button, Card, Chip, SectionTitle, Stepper } from '../../components/ui';
import { BackupError } from '../../data/backup';
import { useApp } from '../../data/store';
import { DEFAULT_SETTINGS, type CustomTag, type LanguageSetting } from '../../data/types';
import { exportBackup, pickBackup, SharingUnavailableError } from '../../services/backupFiles';
import { authenticate, canLock } from '../../services/lock';
import { ensureNotificationPermission } from '../../services/reminders';
import { countKey } from '../../i18n/strings';
import { colors, font, spacing } from '../../theme';

const pad = (n: number) => (n < 10 ? `0${n}` : String(n));

export default function SettingsScreen() {
  const app = useApp();
  const { settings, updateSettings, t } = app;
  const [notificationsDenied, setNotificationsDenied] = useState(false);

  const toggleReminder = async (on: boolean) => {
    if (on) {
      const granted = await ensureNotificationPermission();
      setNotificationsDenied(!granted);
      if (!granted) return;
    }
    updateSettings({ reminderEnabled: on });
  };

  // Import and delete-all replace the settings, which can turn reminders back on: ask for the
  // notification permission as at launch, and turn reminders off if it is not allowed.
  const recheckReminder = async (enabled: boolean) => {
    if (!enabled) return;
    try {
      const granted = await ensureNotificationPermission();
      setNotificationsDenied(!granted);
      if (!granted) updateSettings({ reminderEnabled: false });
    } catch (e) {
      console.error('Failed to ask for notification permission', e);
    }
  };

  const toggleLock = async (on: boolean) => {
    if (on) {
      if (!(await canLock())) {
        Alert.alert(t('security'), t('lockUnavailable'));
        return;
      }
      // Confirm the user can actually unlock before turning the lock on.
      if (!(await authenticate(t('lockPrompt'), t('cancel')))) return;
    }
    updateSettings({ lockEnabled: on });
  };

  const removeTag = (kind: 'symptom' | 'mood', tag: CustomTag) =>
    Alert.alert(t('delete'), t('deleteTagConfirm', { name: tag.label }), [
      { text: t('cancel'), style: 'cancel' },
      { text: t('delete'), style: 'destructive', onPress: () => app.removeCustomTag(kind, tag.id) },
    ]);

  const doExport = async () => {
    try {
      await exportBackup(app.entries, settings, t('backupShareTitle'));
    } catch (e) {
      Alert.alert(t('backup'), e instanceof SharingUnavailableError ? t('sharingUnavailable') : t('exportFailed'));
      if (!(e instanceof SharingUnavailableError)) console.error('Export failed', e);
    }
  };

  const doImport = () =>
    Alert.alert(t('importData'), t('importConfirm'), [
      { text: t('cancel'), style: 'cancel' },
      {
        text: t('importData'),
        onPress: async () => {
          try {
            const data = await pickBackup();
            if (!data) return;
            // Keep this phone's lock setting: a backup from another phone shouldn't lock or unlock this one.
            app.replaceAll(data.entries, { ...data.settings, lockEnabled: settings.lockEnabled });
            await recheckReminder(data.settings.reminderEnabled);
            const n = Object.keys(data.entries).length;
            Alert.alert(t('backup'), t(countKey(n, 'importDoneOne', 'importDone'), { n }));
          } catch (e) {
            const newer = e instanceof BackupError && e.message === 'newerVersion';
            Alert.alert(t('backup'), newer ? t('importNewer') : t('importFailed'));
          }
        },
      },
    ]);

  const doDeleteAll = () =>
    Alert.alert(t('deleteAll'), t('deleteAllConfirm'), [
      { text: t('cancel'), style: 'cancel' },
      {
        text: t('delete'),
        style: 'destructive',
        onPress: () => {
          app.deleteAll();
          recheckReminder(DEFAULT_SETTINGS.reminderEnabled);
        },
      },
    ]);

  const languages: { value: LanguageSetting; label: string }[] = [
    { value: 'system', label: t('languageSystem') },
    { value: 'en', label: t('languageEn') },
    { value: 'el', label: t('languageEl') },
  ];

  return (
    <ScrollView style={styles.screen} contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      <Card>
        <SectionTitle>{t('reminders')}</SectionTitle>
        <Row label={t('reminderEnabled')}>
          <Toggle value={settings.reminderEnabled} onChange={toggleReminder} />
        </Row>
        {notificationsDenied && <Text style={styles.warning}>{t('notificationsDenied')}</Text>}
        {settings.reminderEnabled && (
          <>
            <Row label={t('reminderDaysBefore')}>
              <Stepper
                value={settings.reminderDaysBefore}
                label={String(settings.reminderDaysBefore)}
                min={0}
                max={7}
                onChange={(v) => updateSettings({ reminderDaysBefore: v })}
              />
            </Row>
            <Row label={t('reminderTime')}>
              <Stepper
                value={settings.reminderHour}
                label={`${pad(settings.reminderHour)}:00`}
                min={0}
                max={23}
                onChange={(v) => updateSettings({ reminderHour: v })}
              />
            </Row>
          </>
        )}
      </Card>

      <Card>
        <SectionTitle>{t('security')}</SectionTitle>
        <Row label={t('lockEnabled')}>
          <Toggle value={settings.lockEnabled} onChange={toggleLock} />
        </Row>
      </Card>

      <Card>
        <SectionTitle>{t('language')}</SectionTitle>
        <View style={styles.wrap}>
          {languages.map((l) => (
            <Chip key={l.value} label={l.label} selected={settings.language === l.value} onPress={() => updateSettings({ language: l.value })} />
          ))}
        </View>
      </Card>

      <Card>
        <SectionTitle>{t('customTags')}</SectionTitle>
        <CustomTagList title={t('customSymptoms')} tags={settings.customSymptoms} onRemove={(tag) => removeTag('symptom', tag)} />
        <TagPicker tagIds={[]} selected={[]} labelFor={(id) => id} onToggle={() => {}} onAdd={(l) => app.addCustomTag('symptom', l)} addPlaceholder={t('newTagPlaceholder')} />
        <View style={{ height: spacing.lg }} />
        <CustomTagList title={t('customMoods')} tags={settings.customMoods} onRemove={(tag) => removeTag('mood', tag)} />
        <TagPicker tagIds={[]} selected={[]} labelFor={(id) => id} onToggle={() => {}} onAdd={(l) => app.addCustomTag('mood', l)} addPlaceholder={t('newTagPlaceholder')} />
      </Card>

      <Card>
        <SectionTitle>{t('backup')}</SectionTitle>
        <Button label={t('exportData')} onPress={doExport} />
        <Button label={t('importData')} variant="secondary" onPress={doImport} />
        <View style={{ height: spacing.md }} />
        <Button label={t('deleteAll')} variant="danger" onPress={doDeleteAll} />
      </Card>

      <Text style={styles.about}>{t('about')}</Text>
    </ScrollView>
  );
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <View style={styles.row}>
      <Text style={styles.label}>{label}</Text>
      {children}
    </View>
  );
}

function Toggle({ value, onChange }: { value: boolean; onChange: (v: boolean) => void }) {
  return <Switch value={value} onValueChange={onChange} trackColor={{ false: colors.border, true: colors.accent }} thumbColor={colors.text} />;
}

function CustomTagList({ title, tags, onRemove }: { title: string; tags: CustomTag[]; onRemove: (tag: CustomTag) => void }) {
  const { t } = useApp();
  return (
    <View>
      <Text style={styles.subTitle}>{title}</Text>
      <View style={styles.wrap}>
        {tags.map((tag) => (
          <Pressable key={tag.id} onPress={() => onRemove(tag)} style={styles.customTag} accessibilityLabel={t('deleteTagLabel', { name: tag.label })}>
            <Text style={styles.customTagText}>{tag.label}</Text>
            <Ionicons name="close" size={14} color={colors.textMuted} />
          </Pressable>
        ))}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.bg },
  content: { padding: spacing.lg, paddingBottom: spacing.xl * 2 },
  row: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingVertical: spacing.sm },
  label: { color: colors.text, fontSize: font.body, flex: 1, marginRight: spacing.md },
  warning: { color: colors.danger, fontSize: font.small, marginTop: spacing.xs },
  wrap: { flexDirection: 'row', flexWrap: 'wrap' },
  subTitle: { color: colors.textMuted, fontSize: font.small, marginBottom: spacing.sm },
  customTag: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: colors.surfaceRaised,
    borderRadius: 999,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.xs + 2,
    marginRight: spacing.sm,
    marginBottom: spacing.sm,
  },
  customTagText: { color: colors.text, fontSize: font.body, marginRight: spacing.xs },
  about: { color: colors.textMuted, fontSize: font.small, textAlign: 'center' },
});
