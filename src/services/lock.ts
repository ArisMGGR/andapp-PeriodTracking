import * as LocalAuthentication from 'expo-local-authentication';

/** True if the phone has a fingerprint, face unlock, PIN, pattern or password set up. */
export async function canLock(): Promise<boolean> {
  const level = await LocalAuthentication.getEnrolledLevelAsync();
  return level !== LocalAuthentication.SecurityLevel.NONE;
}

/** Shows the system unlock prompt (fingerprint, falling back to the phone's PIN/pattern). */
export async function authenticate(promptMessage: string, cancelLabel: string): Promise<boolean> {
  const result = await LocalAuthentication.authenticateAsync({ promptMessage, cancelLabel });
  return result.success;
}
