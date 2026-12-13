# Plaza and show cast

Run `python3 models/brands/make.py` from the repository root with Pillow, NumPy and PyYAML. Copy the bbmodels to BetterModel/models, restart BetterModel and rebuild the merged pack. The [layout](../../layouts/brands.json) owns each fixed placement. All models stand at bottom centre and face local -Z. Each uses one bone. [Previews](preview/) show the front. Dimensions below are nominal block envelopes, allowing for projecting details.

| Model | Size in blocks | Cubes | Motion and use |
|---|---|---|---|
| brand_carousel | 8.7 x 3.25 x 8.7 | 60 | idle, one turn in 30 s above the central plinth |
| brand_&lt;id&gt;_sign | 9.38 x 2.5 x 2.6 | 13 each | Fixed above each arch including brackets |
| brand_&lt;id&gt;_photo | 2.25 x 2.13 x 0.13 | 5 each | Above head height on the portrait wall |
| brand_bulbuc_drop | 0.63 x 1.5 x 0.75 | 10 | Bottle |
| brand_transilvampira_drop | 1.25 x 1.25 x 0.25 | 5 | Bat doubloon |
| brand_emagie_drop | 1 x 1.31 x 0.88 | 9 | Magic parcel |
| brand_ladita_drop | 0.88 x 1.19 x 0.82 | 9 | Apple |
| brand_opa_drop | 1.25 x 1.44 x 0.25 | 5 | Instant print |
| brand_alolo_drop | 1.13 x 1 x 0.69 | 11 | Router |
| brand_talpici_drop | 0.75 x 1 x 1.25 | 11 | High top |
| brand_vinacu_drop | 1.19 x 0.94 x 0.88 | 16 | Taxi |
| brand_puf_drop | 0.88 x 1.44 x 0.5 | 8 | Lotion |
| brand_incaunu_drop | 1.25 x 1.63 x 0.32 | 14 | Clapperboard |

The show driver owns throw, spin and despawn for each static drop. Give the print and coin a yaw facing the crowd at the end of the throw. Keep the narrow edge visible only during the spin.
