# Backend handoff to Mahdi

Author: Vajihe Ansari. Version: 1.0.0. Personal-fork handoff; university publication and merging require separate approval.

## Integration baseline

Checked shared heads: team/image `856f35cb`; codex/clip-clustering `87512d63`. The latter already adds BYOL/Painter genre/style feature services, fields, embedding endpoint and clustering/UI work. Those implementations are not duplicated or modified here. This change is based on team/image and touches only native persisted-tag filtering and its tests.

Existing tag TEXT search is reused. Missing original classification type filtering is added as an optional operation parameter `concept_type`, accepting exactly `concept`, `genre` or `style`. It is ANDed with label and optional canonical `classifier` **on the same stored row**, before distinct-image limit selection. No model/scoring changes or re-ingestion.

## API contract

`POST /api/{schema}/query`, Content-Type: application/json:

```json
{"inputs":{"text":{"type":"TEXT","data":"abstract"}},"operations":{"search":{"field":"iarttags","inputs":{"q":"text"},"parameters":{"concept_type":"genre","classifier":"KaggleResnetClassifier","limit":"100"}}},"output":"search"}
```

For style change concept_type to `style`. For generic tags omit it. `concept` means the original classifiers' generic concept output, not a subject ontology. Existing case-insensitive literal label substring behavior remains; blank queries are 400, valid no-match is 200/empty. Invalid concept_type (including `subject`) is 400. Canonical classifier names, limit 1..1000/default100 and iarttags.label alias retain the existing contract. A nonblank label query is still required; no facet-browse endpoint is added.

Response shape (illustrative values):

```json
{"retrievables":[{"id":"<stored image UUID>","score":0.0,"tagMatches":[{"id":"<stored descriptor UUID>","field":"iarttags","values":{"label":"abstract","confidence":0.99,"classifier":"KaggleResnetClassifier","plugin":"<original plugin>","version":"<original version>","concept_type":"genre","source_revision":"<original revision>","position":0}}]}]}
```

Read all values from tagMatches, not the legacy flattened descriptor map. Original confidence/provenance/position remain unchanged; search score0 is not classifier confidence. Images remain distinct and UUID-ordered; matching descriptors retain original per-classifier positions. Configuration needs the existing PostgreSQL connection plus IartClassification field named iarttags; no extra model service/configuration is needed for querying stored tags. Existing portable package `demo-data/iart-tags-50` supplies isolated imports; never initialize/reset the retained evaluation schema.

## Subject semantics: verified upstream, do not alias

Pinned iART root references frontend `4064920bab6501f7ae2d499ecd66f4b13bbd056e` and indexer `4e918250230594c7c09f26ab96cd664b7a392870`.

- Original Kaggle classifier emits distinct `style` and `genre` concepts (kaggle_classifier.py lines116/123); the other four emit `concept`.
- Original frontend app.config.js configures **metadata** facets `meta.depicts` and `meta.genre`; locales/en.json calls these Depicts and Genre. These are separate from predicted Kaggle concepts.
- Original indexer search.py lines386–420 searches classifier_text or nested metadata names/values. There is no literal classifier concept_type `subject` in the pinned classifiers.
- Therefore predicted genre/style filters here are not a reproduction of metadata genre/depicts facets or Elasticsearch stemming/Boolean search. Do not silently map subject to Iconclass, concept or genre. The 50-image tag-only schema has no depicts/subject metadata; a faithful metadata subject filter needs that separate data and contract.

Sources: [frontend config](https://github.com/TIBHannover/iart-frontend/blob/4064920bab6501f7ae2d499ecd66f4b13bbd056e/app.config.js), [labels](https://github.com/TIBHannover/iart-frontend/blob/4064920bab6501f7ae2d499ecd66f4b13bbd056e/src/locales/en.json), [classifier](https://github.com/TIBHannover/iart-indexer/blob/4e918250230594c7c09f26ab96cd664b7a392870/src/iart_indexer/plugins/classifier/kaggle_classifier.py), [search](https://github.com/TIBHannover/iart-indexer/blob/4e918250230594c7c09f26ab96cd664b7a392870/src/iart_indexer/search.py).

## Existing multi-feature fusion

Reuse factory `WeightedScoreFusion` with input operations in deterministic order:

```json
{"factory":"WeightedScoreFusion","inputs":{"a":"clipResults","b":"byolResults"},"parameters":{"weights":"0.75,0.25","p":"1.0","normalize":"true"}}
```

Insert this operation after existing feature retrievers in the normal query operations map and select its alias as output. Actual field names/checkpoints/dimensions must follow Mahdi's existing feature configuration; do not mix clip and iartclip embeddings or assume their rankings are equal. Feature streams must use the same image UUIDs/collection.

For two populated streams and p=1, normalized score is the existing weighted mean (0.8 and0.4 with weights0.75/0.25 gives0.7). No new algorithm is introduced and no fusion production code is changed.

Existing limitations to respect: provide exactly one nonnegative weight per stream with positive sum; surplus weights currently trigger an incorrect subList truncation. One populated stream returns early without weighting. Infinity mode ignores weights, as its factory warns. Fusion keeps the first result's descriptor/attribute payload and does not itself sort emissions. Tag predicates have score0 and must not be used as confidence-weighted feature streams. This review does not establish equivalence to original iART multi-feature ranking or calibration across feature checkpoints. Those existing edge cases are outside this small filter handoff.

## Verification

Source collection: 50 images /2,494 tags. Independent read-only SQL on retained rows: abstract all types33images/160tags; concept23/133; genre23/23; style4/4. PostgreSQL/HTTP results and any build blockers are recorded in the accompanying local checkpoint; do not treat these oracle counts alone as an executed new-code HTTP test. No inference, ingestion, UI or teammate implementation changes.

Mahdi's checked configuration already declares clip (512), byol (256), paintergenre (256) and painterstyle (256), with COSINE. Reuse those fields and services; predicted tag concept_type genre/style is separate from those feature vectors. No BYOL/Painter service or embedding implementation is added here.

Do not use the existing FieldLookupLateFilter unmodified as an all-tags gate: it currently associateBy(retrievableId) and retains a single descriptor per image. That is insufficient for many iART labels on the same image. This patch supplies correct standalone tag-filter image sets; it does not claim a tested hard intersection of fused feature scores with those sets. Such composition needs an explicitly reviewed many-tag/ID-set contract rather than a silent one-descriptor shortcut.

Final verification: 32 targeted tests passed (20 HTTP fixture cases,11 real isolated PostgreSQL cases,1 existing fusion contract case). Nine additional live native API checks against the retained 50-image/2494-tag schema matched independent SQL, including all returned tag IDs/values and float32 confidence bits. Abstract: all33/160, genre23/23, style4/4, concept23/133; combined classifier filters, limit5, no match and subject400 passed. All four source-table fingerprints stayed identical. Owned temporary API stopped; no models or ingestion run. The first run exposed a shared test-fixture count inconsistency; genre/style fixture rows were moved into the declared setup dataset and the affected suite passed afterward.
