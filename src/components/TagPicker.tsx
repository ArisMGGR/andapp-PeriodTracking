import { useState } from 'react';
import { StyleSheet, TextInput, View } from 'react-native';

import { colors, font, radius, spacing } from '../theme';
import { Chip } from './ui';

interface Props {
  tagIds: string[];
  selected: string[];
  labelFor: (id: string) => string;
  onToggle: (id: string) => void;
  onAdd: (label: string) => void;
  addPlaceholder: string;
}

/** Chips for built-in and custom tags, plus a field to create a new custom tag. */
export function TagPicker({ tagIds, selected, labelFor, onToggle, onAdd, addPlaceholder }: Props) {
  const [text, setText] = useState('');
  const submit = () => {
    if (text.trim()) onAdd(text.trim());
    setText('');
  };
  return (
    <View>
      <View style={styles.wrap}>
        {tagIds.map((id) => (
          <Chip key={id} label={labelFor(id)} selected={selected.includes(id)} onPress={() => onToggle(id)} />
        ))}
      </View>
      <TextInput
        value={text}
        onChangeText={setText}
        onSubmitEditing={submit}
        onBlur={submit}
        placeholder={`+ ${addPlaceholder}`}
        placeholderTextColor={colors.textMuted}
        style={styles.input}
        returnKeyType="done"
        maxLength={30}
      />
    </View>
  );
}

const styles = StyleSheet.create({
  wrap: { flexDirection: 'row', flexWrap: 'wrap' },
  input: {
    color: colors.text,
    fontSize: font.body,
    borderWidth: 1,
    borderColor: colors.border,
    borderStyle: 'dashed',
    borderRadius: radius.round,
    paddingHorizontal: spacing.md,
    paddingVertical: spacing.sm,
    alignSelf: 'flex-start',
    minWidth: 140,
  },
});
