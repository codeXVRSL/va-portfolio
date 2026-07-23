import type { Metadata } from 'next';
import Script from 'next/script';
import { Instrument_Serif, Inter, JetBrains_Mono } from 'next/font/google';
import './globals.css';
import Shell from './components/Shell';

const display = Instrument_Serif({
  weight: ['400'],
  style: ['normal', 'italic'],
  subsets: ['latin'],
  variable: '--font-display',
  display: 'swap',
});

const sans = Inter({
  subsets: ['latin'],
  variable: '--font-sans',
  display: 'swap',
});

const mono = JetBrains_Mono({
  subsets: ['latin'],
  variable: '--font-mono',
  display: 'swap',
});

export const metadata: Metadata = {
  title: 'Jamaica Tinguha — Social Media Manager & Content Creator',
  description:
    'Portfolio of Jamaica Tinguha — Social Media Manager, Content Creator, and Virtual Assistant helping real estate professionals, growing brands, and busy entrepreneurs grow online.',
  openGraph: {
    title: 'Jamaica Tinguha — Social Media Manager & Content Creator',
    description:
      'Social media that turns followers into clients. Strategy, content, short-form video, and reliable VA support.',
    type: 'website',
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={`${display.variable} ${sans.variable} ${mono.variable}`}>
      <body>
        <Shell>{children}</Shell>
        {/* AI chat assistant (handled platform). If the platform is offline
            the bubble simply doesn't render — no impact on the site. */}
        <Script
          src="https://premier-lucas-truck-beginning.trycloudflare.com/widget.js"
          data-agent="0ee10f9c-dd54-408b-ac4d-8073097254b0"
          strategy="lazyOnload"
        />
      </body>
    </html>
  );
}
