// Red and black theme. Every color in the app comes from here.

export const colors = {
  bg: '#0d0d0d',
  surface: '#1a1a1a',
  surfaceRaised: '#242424',
  border: '#2e2e2e',
  text: '#f2f2f2',
  textMuted: '#a0a0a0',
  accent: '#d32f2f',
  accentHover: '#ff4444',
  danger: '#ff6b6b',
  onAccent: '#ffffff',

  // Calendar markings
  flowLight: '#e57373',
  flowMedium: '#d32f2f',
  flowHeavy: '#8e0000',
  predicted: '#d32f2f', // drawn as an outline
  fertile: '#3a1f1f',
  ovulation: '#5c2a2a',
  today: '#f2f2f2',
} as const;

export const spacing = { xs: 4, sm: 8, md: 12, lg: 16, xl: 24 } as const;

export const radius = { sm: 6, md: 10, lg: 16, round: 999 } as const;

export const font = { small: 12, body: 15, title: 18, heading: 22, big: 32 } as const;
