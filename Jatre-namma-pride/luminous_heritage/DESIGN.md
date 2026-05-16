---
name: Luminous Heritage
colors:
  surface: '#131313'
  surface-dim: '#131313'
  surface-bright: '#393939'
  surface-container-lowest: '#0e0e0e'
  surface-container-low: '#1b1b1b'
  surface-container: '#1f1f1f'
  surface-container-high: '#2a2a2a'
  surface-container-highest: '#353535'
  on-surface: '#e2e2e2'
  on-surface-variant: '#e0c0b2'
  inverse-surface: '#e2e2e2'
  inverse-on-surface: '#303030'
  outline: '#a78b7e'
  outline-variant: '#584238'
  surface-tint: '#ffb693'
  primary: '#ffb693'
  on-primary: '#562000'
  primary-container: '#ea6b1e'
  on-primary-container: '#4b1b00'
  inverse-primary: '#a04100'
  secondary: '#fff9ef'
  on-secondary: '#3a3000'
  secondary-container: '#ffdb3c'
  on-secondary-container: '#725f00'
  tertiary: '#ffb77d'
  on-tertiary: '#4d2600'
  tertiary-container: '#da7700'
  on-tertiary-container: '#432100'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#ffdbcc'
  primary-fixed-dim: '#ffb693'
  on-primary-fixed: '#351000'
  on-primary-fixed-variant: '#7a3000'
  secondary-fixed: '#ffe16d'
  secondary-fixed-dim: '#e9c400'
  on-secondary-fixed: '#221b00'
  on-secondary-fixed-variant: '#544600'
  tertiary-fixed: '#ffdcc3'
  tertiary-fixed-dim: '#ffb77d'
  on-tertiary-fixed: '#2f1500'
  on-tertiary-fixed-variant: '#6e3900'
  background: '#131313'
  on-background: '#e2e2e2'
  surface-variant: '#353535'
typography:
  display-lg:
    fontFamily: Playfair Display
    fontSize: 48px
    fontWeight: '700'
    lineHeight: 56px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Playfair Display
    fontSize: 36px
    fontWeight: '700'
    lineHeight: 44px
    letterSpacing: -0.02em
  headline-md:
    fontFamily: Playfair Display
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
  body-lg:
    fontFamily: Inter
    fontSize: 18px
    fontWeight: '400'
    lineHeight: 28px
  body-md:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  label-caps:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: '700'
    lineHeight: 16px
    letterSpacing: 0.1em
  button-text:
    fontFamily: Inter
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 20px
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  unit: 8px
  container-margin-mobile: 20px
  container-margin-desktop: 80px
  gutter: 16px
  stack-sm: 8px
  stack-md: 16px
  stack-lg: 32px
  section-gap: 64px
---

## Brand & Style

The design system embodies a "Cultural-Futurism" aesthetic, blending the raw, rhythmic energy of a Karnataka village fair (Jatre) with the precision of a high-end luxury fintech application. It is designed for a modern audience that seeks a premium, immersive way to engage with traditional heritage.

The style is defined as **Luminous Glassmorphism**. It utilizes deep, infinite black backgrounds to create a "night-fair" atmosphere, allowing burnt orange gradients and glowing gold accents to pop like lit lanterns. The interface feels weightless, using translucent layers and high-fidelity blurs to create depth and a sense of "Play Store Showcase" quality. Every interaction should feel cinematic, evoking the warmth of a celebration and the sophistication of modern technology.

## Colors

This design system uses a strictly **Dark Mode** foundation to maximize the "Lantern" effect.

*   **Primary (Burnt Orange):** Used for primary actions and energetic focal points. It represents the earth and fire of traditional festivities.
*   **Secondary (Glowing Gold):** Reserved for high-value accents, borders, and status indicators. It provides the "luxury" finish.
*   **Neutral (Deep Black):** The canvas for the entire experience. It is pure #000000 to ensure OLED screens provide infinite depth.
*   **Glass Surfaces:** Semi-transparent whites and golds are used to create layers. These surfaces must have a `backdrop-filter: blur(20px)` to maintain legibility and a premium feel.

## Typography

The typography strategy pairs **Playfair Display** (for traditional, high-end editorial elegance) with **Inter** (for technical precision and readability). 

- **Headlines:** Use Playfair Display to evoke a sense of history and prestige.
- **Body & UI:** Use Inter for all functional text, navigation, and data to maintain the fintech-inspired clarity.
- **Micro-copy:** Use uppercase labels with increased letter spacing for a "gallery" or "museum" catalog feel.

## Layout & Spacing

The layout follows a **Fixed Grid** philosophy for desktop (centering content for a cinematic feel) and a **Fluid 4-column Grid** for mobile. 

- **Negative Space:** Use generous vertical spacing (`section-gap`) to allow the glassmorphic elements to breathe.
- **Safe Areas:** Maintain a minimum 20px margin on mobile to ensure content doesn't feel cramped against the screen edges.
- **Rhythm:** All spacing must be multiples of 8px to maintain a rigid, professional structure beneath the soft visual effects.

## Elevation & Depth

Depth is not achieved through standard shadows, but through **Luminance and Blur**.

1.  **Level 1 (Base):** Pure #000000 background.
2.  **Level 2 (Cards):** Glassmorphic surfaces with a 5% white tint and 20px backdrop blur. Borders are 1px thick with a 20% gold opacity.
3.  **Level 3 (Pop-ups/Modals):** Glassmorphic surfaces with 10% white tint and a soft "Gold Glow" (a spread-out, low-opacity gold shadow: `0px 10px 40px rgba(255, 215, 0, 0.15)`).
4.  **Interactive Elements:** FABs and primary buttons feature a "Lantern Glow"—a radial gradient of Burnt Orange that spills onto the surfaces behind them.

## Shapes

The shape language is consistently **Rounded (Level 2)**. 

- **Standard Elements:** Buttons, input fields, and small cards use a 0.5rem (8px) radius.
- **Large Containers:** Featured cards and modals use 1.5rem (24px) to create a soft, inviting feel that contrasts with the technical dark background.
- **Pill Shapes:** Reserved exclusively for Chips and Tags to differentiate them from actionable buttons.

## Components

### Buttons
Primary buttons use a **Burnt Orange Gradient** (linear, 45 degrees) with white text. They should have a subtle outer glow of the same color. Secondary buttons use a transparent background with a 1px Gold border.

### Glass Cards
Cards are the primary container. They must feature a 1px "inner-light" stroke on the top and left edges (0.3 opacity white) to simulate light hitting glass.

### Floating Action Button (FAB)
The FAB is a circular element featuring the secondary Gold color. It must have a "Lantern" glow—a large, soft gold shadow that pulses slightly during idle states.

### Input Fields
Inputs are dark glass containers with bottom-only borders in Gold. When focused, the bottom border glows and the label (Inter) shifts upward.

### Lists & Navigation
List items are separated by thin, 10% opacity Gold lines. The Bottom Navigation bar is a floating glass dock with a heavy backdrop blur, positioned 16px from the bottom of the screen.

### Cinematic Lanterns
A decorative component used for headers: A soft, radial gradient of Burnt Orange (#CC5500) at 20% opacity, placed behind text to simulate the glow of a distant festival lantern.