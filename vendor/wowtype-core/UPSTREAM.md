# Vendored WowType core

Copied from Gloridust/WowType `core/` (v0.7.16, commit `86ba6b7a42d4d32d3287ed22e4e1fbc08258059f`).
The upstream package declares `MIT OR Apache-2.0`; this vendored source is distributed under either license. License texts: https://opensource.org/license/mit and https://www.apache.org/licenses/LICENSE-2.0

The Android package manifest omits the optional desktop voice and sync dependencies. The Android build links the static C ABI library. The Rust library target is also available for the upstream integration tests and tools.

The Android C ABI also exposes `wowtype_engine_associate` for contextual continuation from the editor text.
