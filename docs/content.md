# Typed content (T014)

The desktop game loads `core/src/main/resources/content/catalog.json` on startup. It lists bundled JSON files, each of which is an array of records. A record has a `type`, stable namespaced `id`, and display `name`. IDs use lower-case `namespace:path`; slash-separated path segments are allowed. IDs must be unique across all files and record types.

- `enemy`: requires positive integer `maxHealth`.
- `encounter`: requires a non-empty array of enemy IDs in `enemies`. Repeated IDs here represent multiple enemies, not duplicate definitions.

Use `ContentCatalog.enemy(ContentId)` and `ContentCatalog.encounter(ContentId)` for typed lookups. The loader reads all definitions before resolving references, so file order does not affect valid references. Missing or wrong-type references identify the referring file, record name, field, and target ID. Duplicate errors also name the first definition. Invalid bundles fail as a whole; no partial catalog is published. Add any new data file to the manifest and run `:core:test`.
