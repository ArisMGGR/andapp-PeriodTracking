import { Ionicons } from '@expo/vector-icons';
import { useCallback, useEffect, useRef, useState, type ReactNode } from 'react';
import { AppState, BackHandler, StyleSheet, Text, View } from 'react-native';

import { useApp } from '../data/store';
import { authenticate } from '../services/lock';
import { colors, font, spacing } from '../theme';
import { Button } from './ui';

/** Re-lock only after the app has been in the background this long (share sheet, file picker…). */
const RELOCK_AFTER_MS = 60 * 1000;

export function LockGate({ children }: { children: ReactNode }) {
  const { settings, t } = useApp();
  const [locked, setLocked] = useState(settings.lockEnabled);
  const authenticating = useRef(false);
  // The screens are only mounted after the first unlock. A later relock covers them instead of
  // unmounting them, so the user comes back to the screen they were on.
  const [unlockedOnce, setUnlockedOnce] = useState(!settings.lockEnabled || !locked);
  const backgroundSince = useRef<number | null>(null);

  const unlock = useCallback(async () => {
    if (authenticating.current) return;
    authenticating.current = true;
    try {
      if (await authenticate(t('lockPrompt'), t('cancel'))) {
        setLocked(false);
        setUnlockedOnce(true);
      }
    } catch (e) {
      console.error('Authentication failed', e);
    } finally {
      authenticating.current = false;
    }
  }, [t]);

  // Prompt right away on launch.
  useEffect(() => {
    if (locked) unlock();
    // Only on first mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const sub = AppState.addEventListener('change', (state) => {
      if (!settings.lockEnabled || authenticating.current) return;
      if (state === 'background') {
        backgroundSince.current = Date.now();
      } else if (state === 'active' && backgroundSince.current !== null) {
        const away = Date.now() - backgroundSince.current;
        backgroundSince.current = null;
        if (away >= RELOCK_AFTER_MS) {
          setLocked(true);
          unlock();
        }
      }
    });
    return () => sub.remove();
  }, [settings.lockEnabled, unlock]);

  const showLock = settings.lockEnabled && locked;

  // While the lock covers the screens, Back must not navigate inside them: it leaves the app instead.
  useEffect(() => {
    if (!showLock) return;
    const sub = BackHandler.addEventListener('hardwareBackPress', () => {
      BackHandler.exitApp();
      return true;
    });
    return () => sub.remove();
  }, [showLock]);

  const lockScreen = (
    <View style={[styles.container, unlockedOnce && StyleSheet.absoluteFill]}>
      <Ionicons name="lock-closed" size={64} color={colors.accent} />
      <Text style={styles.title}>{t('locked')}</Text>
      <View style={styles.button}>
        <Button label={t('unlock')} onPress={unlock} />
      </View>
    </View>
  );

  if (!unlockedOnce) return showLock ? lockScreen : <>{children}</>;

  return (
    <View style={styles.fill}>
      <View style={styles.fill} importantForAccessibility={showLock ? 'no-hide-descendants' : 'auto'}>
        {children}
      </View>
      {showLock && lockScreen}
    </View>
  );
}

const styles = StyleSheet.create({
  fill: { flex: 1 },
  container: { flex: 1, backgroundColor: colors.bg, alignItems: 'center', justifyContent: 'center', padding: spacing.xl },
  title: { color: colors.text, fontSize: font.heading, fontWeight: '700', marginTop: spacing.lg, marginBottom: spacing.xl },
  button: { width: 200 },
});
