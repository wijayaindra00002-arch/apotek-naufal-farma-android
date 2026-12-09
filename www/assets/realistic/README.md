# Realistic pharmacy assets (Android WebView)

This directory contains offline SVG assets used by the POS UI.

## Integration map
- `icons/barcode.svg`: four barcode scan entry points.
- `icons/printer.svg`: Bluetooth thermal printer settings heading.
- `icons/cart.svg`: cashier cart heading.
- `icons/inventory.svg`: inventory heading.
- `icons/reports.svg`: reports heading.
- `states/success.svg`: saved-sale confirmation.

## Android sizing
SVG files use a 24x24 or 100x100 viewBox and scale with CSS dp sizes. They remain vector assets in Android System WebView and do not require density-specific PNG copies. Keep decorative UI icons at 20–32 dp and state icons at 38 dp. The CSS motion system is offline and honors `prefers-reduced-motion`.

## Safety
Only visual markup, SVG assets and CSS are changed. Keep business logic, element IDs, event handlers, local data schema, scanner integration, Bluetooth printer integration, and navigation unchanged.
