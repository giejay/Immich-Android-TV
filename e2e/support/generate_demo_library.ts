import { demoLibraryRoot, generateDemoLibrary } from './demo_library.js'

const written = generateDemoLibrary()
console.log(`demo library ready in ${demoLibraryRoot} (${written} new files)`)
