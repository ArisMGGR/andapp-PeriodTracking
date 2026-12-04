import type { ReactNode } from 'react';
import { Pressable, StyleSheet, Text, View, type ViewStyle } from 'react-native';

import { colors, font, radius, spacing } from '../theme';

export function Card({ children, style }: { children: ReactNode; style?: ViewStyle }) {
  return <View style={[styles.card, style]}>{children}</View>;
}

export function SectionTitle({ children }: { children: ReactNode }) {
  return <Text style={styles.sectionTitle}>{children}</Text>;
}

export function Chip({ label, selected, onPress, onLongPress }: { label: string; selected: boolean; onPress: () => void; onLongPress?: () => void }) {
  return (
    <Pressable
      onPress={onPress}
      onLongPress={onLongPress}
      style={[styles.chip, selected && styles.chipSelected]}
      accessibilityRole="checkbox"
      accessibilityState={{ checked: selected }}
    >
      <Text style={[styles.chipText, selected && styles.chipTextSelected]}>{label}</Text>
    </Pressable>
  );
}

export function Button({
  label,
  onPress,
  variant = 'primary',
  disabled,
}: {
  label: string;
  onPress: () => void;
  variant?: 'primary' | 'secondary' | 'danger';
  disabled?: boolean;
}) {
  return (
    <Pressable
      onPress={onPress}
      disabled={disabled}
      style={({ pressed }) => [
        styles.button,
        variant === 'primary' && { backgroundColor: pressed ? colors.accentHover : colors.accent },
        variant === 'secondary' && [styles.buttonOutline, pressed && { borderColor: colors.accentHover }],
        variant === 'danger' && [styles.buttonOutline, { borderColor: colors.danger }],
        disabled && { opacity: 0.4 },
      ]}
    >
      <Text style={[styles.buttonText, variant === 'danger' && { color: colors.danger }]}>{label}</Text>
    </Pressable>
  );
}

/** Small "- value +" control. */
export function Stepper({ value, label, onChange, min, max }: { value: number; label: string; onChange: (v: number) => void; min: number; max: number }) {
  return (
    <View style={styles.stepper}>
      <Pressable onPress={() => onChange(Math.max(min, value - 1))} style={styles.stepBtn} hitSlop={8} disabled={value <= min}>
        <Text style={[styles.stepBtnText, value <= min && styles.stepDisabled]}>−</Text>
      </Pressable>
      <Text style={styles.stepValue}>{label}</Text>
      <Pressable onPress={() => onChange(Math.min(max, value + 1))} style={styles.stepBtn} hitSlop={8} disabled={value >= max}>
        <Text style={[styles.stepBtnText, value >= max && styles.stepDisabled]}>+</Text>
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  card: {
    backgroundColor: colors.surface,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.border,
    padding: spacing.lg,
    marginBottom: spacing.lg,
  },
  sectionTitle: { color: colors.accent, fontSize: font.small, fontWeight: '700', textTransform: 'uppercase', letterSpacing: 1, marginBottom: spacing.md },
  chip: {
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
    borderRadius: radius.round,
    borderWidth: 1,
    borderColor: colors.border,
    backgroundColor: colors.surfaceRaised,
    marginRight: spacing.sm,
    marginBottom: spacing.sm,
  },
  chipSelected: { backgroundColor: colors.accent, borderColor: colors.accent },
  chipText: { color: colors.text, fontSize: font.body },
  chipTextSelected: { color: colors.onAccent, fontWeight: '600' },
  button: { paddingVertical: spacing.md, paddingHorizontal: spacing.lg, borderRadius: radius.md, alignItems: 'center', marginBottom: spacing.sm },
  buttonOutline: { borderWidth: 1, borderColor: colors.accent, backgroundColor: 'transparent' },
  buttonText: { color: colors.text, fontSize: font.body, fontWeight: '600' },
  stepper: { flexDirection: 'row', alignItems: 'center' },
  stepBtn: { width: 36, height: 36, borderRadius: radius.round, backgroundColor: colors.surfaceRaised, alignItems: 'center', justifyContent: 'center' },
  stepBtnText: { color: colors.accent, fontSize: font.title, fontWeight: '700' },
  stepDisabled: { color: colors.border },
  stepValue: { color: colors.text, fontSize: font.body, minWidth: 64, textAlign: 'center' },
});
