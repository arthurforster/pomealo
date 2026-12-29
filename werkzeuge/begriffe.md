# Terms

The fixed terms of the app. Every translation uses one word per term and sticks to it.

**Mealie comes first:** people switch between the app and Mealie’s web page, so use the word your language has in Mealie. You find it under the given key in Mealie’s own language files, `frontend/app/lang/messages/<language>.json` in the [Mealie repository](https://github.com/mealie-recipes/mealie/tree/mealie-next/frontend/app/lang/messages). Only choose another word if Mealie’s is untranslated or plainly wrong. The German column shows what the app says and, in brackets, what Mealie says if that differs.

## Recipes

| English | German | Key in Mealie | What it means |
|---|---|---|---|
| Recipe | Rezept | `general.recipe` | One dish with its ingredients and steps. |
| Ingredient | Zutat | `recipe.ingredient` | One line of a recipe, such as “2 cups flour”. |
| Step | Schritt | `recipe.step-index` | One numbered part of the instructions. |
| Section | Abschnitt | `recipe.section-title` | A heading that groups ingredients or steps, such as “For the dough”. |
| Servings | Portionen | `recipe.servings` | How many people a recipe is meant for. |
| Yield | Ergibt (Portionsangabe) | `recipe.yield` | What comes out of a recipe when it isn’t counted in servings, such as “2 loaves”. |
| Prep time | Vorbereitung | `recipe.prep-time` | Time before the cooking starts. |
| Cook time | Kochzeit | `recipe.perform-time` | Time on the stove or in the oven. |
| Total time | Gesamtzeit | `recipe.total-time` | Everything together. |
| Nutrition | Nährwerte | `recipe.nutrition` | Calories, protein, fat and so on. |
| Note | Notiz | `recipe.note` | A remark on a recipe, a step or a day of the plan. |
| Assets | Anhänge | `asset.assets` | Files attached to a recipe, such as a PDF. |
| Comment | Kommentar | `recipe.comment` | What members write below a recipe. |
| Rating | Bewertung | `general.rating` | One to five stars. |
| Favorites | Favoriten | `general.favorites` | Recipes marked with the heart. |
| Timeline | Verlauf (Zeitstrahl) | `recipe.timeline` | History of a recipe or of the household: what was cooked and changed. |
| I made this | Gekocht (Ich hab's gemacht) | `recipe.made-this` | Records that a dish was cooked. Use the wording Mealie has for it. |
| Locked | Gesperrt | `recipe.locked` | Only the owner and admins may change the recipe. |
| Landscape view | Querformat | `recipe.landscape-view-coming-soon` | Wide layout of a recipe in the browser. |
| Substitute | Ersatz (Alternativen) | `recipe.substitutions` | A food that can take the place of another one. |

## Organizing

| English | German | Key in Mealie | What it means |
|---|---|---|---|
| Cookbook | Kochbuch | `cookbook.cookbook` | A saved filter: it collects every recipe that meets its conditions. |
| Category | Kategorie | `category.category` | Broad group of recipes, such as “Desserts”. |
| Tag | Tag (Schlagwort) | `tag.tag` | Free keyword on a recipe, such as “quick”. |
| Tool | Küchengerät (Utensil) | `tool.tool` | Kitchen equipment, never software. |
| Food | Lebensmittel | `shopping-list.food` | Anything that can be an ingredient. A noun that can be counted here, not “a meal”. |
| Unit | Einheit | `recipe.unit` | Unit of measure, such as gram or cup. |
| Alias / other name | Anderer Name | `data-pages.create-alias` | A second name under which Mealie recognizes a food or unit. |
| Merge | Zusammenführen | `data-pages.foods.combine-food` | Turns two entries into one. Mealie also says “combine”. |
| Starter set | Grundbestand (Musterdaten) | `data-pages.seed-data` | Foods, units and labels Mealie brings along. Mealie calls it seed data. |

## Meal plan and shopping

| English | German | Key in Mealie | What it means |
|---|---|---|---|
| Meal plan | Planer, Essensplan | `meal-plan.meal-planner` | Which dish is eaten on which day. |
| Meal plan rules | Würfelregeln (Essensplan-Regeln) | `meal-plan.meal-plan-rules` | Which recipes the dice may pick on which day. |
| Breakfast | Frühstück | `meal-plan.breakfast` | Meal of the day. |
| Lunch | Mittagessen | `meal-plan.lunch` | Meal of the day. |
| Dinner | Abendessen | `meal-plan.dinner` | Meal of the day. |
| Side | Beilage | `meal-plan.side` | A dish served next to the main one, not a direction. |
| Snack | Snack (Zwischenmahlzeit) | `meal-plan.snack` | Something small between meals. |
| Drink | Getränk | `meal-plan.drink` | Noun. |
| Dessert | Nachtisch (Nachspeise) | `meal-plan.dessert` | Sweet dish after the meal. |
| Shopping list | Einkaufsliste | `shopping-list.shopping-list` | List with items to buy. |
| Label | Einkaufskategorie (Label) | `shopping-list.label` | Group on the shopping list, such as “Produce” or “Dairy”. It belongs to a food, not to a recipe. |

## People and server

| English | German | Key in Mealie | What it means |
|---|---|---|---|
| Household | Haushalt | `household.household` | People who share a meal plan and shopping lists. |
| Group | Gruppe | `group.group` | Several households that share all recipes, categories and foods. |
| Member | Mitglied | `profile.members` | A person in a household. |
| User | Nutzer (Benutzer) | `user.user` | An account on the server, as admins see it. |
| Admin | Admin | `user.admin` | May change everything on the server. |
| Invite link | Einladungslink | `profile.invite-link` | Lets someone create an account in the household. |
| API token | API-Token, Schlüssel | `settings.token.api-token` | A key that lets a device or program sign in. |
| Notifications | Benachrichtigungen | `profile.notifiers` | Mealie tells other services that something happened. Mealie’s own word is “notifiers”. |
| Webhook | Webhook | `settings.webhooks.webhooks` | An address Mealie calls every day with the meal plan. |
| Recipe action | Rezept-Aktion | `recipe.recipe-actions` | An own entry in the menu of every recipe that opens or calls an address. |
| AI provider | KI-Anbieter | `group.ai-provider-settings.ai-provider` | A service such as OpenAI or Ollama that Mealie uses. |
| Import | Importieren | `general.import` | Bring in a recipe from a link, photo, text or file. |
| Data migration | Datenumzug (Datenmigration) | `profile.data-migrations` | Bring in a whole collection from another program. |
| Backup | Sicherung | `settings.backup-and-exports` | A copy of the whole server. |
| Restore | Wiederherstellen | `settings.backup.restore-backup` | Replace everything on the server with a backup. |
| Maintenance | Wartung | `sidebar.maintenance` | Cleaning up files on the server. |
## Words with more than one meaning

Each meaning has its own text in the app, even where the English is the same. The comment above a text says which one is meant.

| English | Meaning in the app |
|---|---|
| Set | Verb: choose a value; “not set” means empty. A noun only in “starter set”. |
| Open | Verb: show something. Only in “Open invitations” an adjective: not used yet. |
| Order | Noun: the sequence of entries. Nothing is bought here. |
| Share | Verb: pass on a link or file. |
| Rate | Verb: give stars. |
| Clear | Verb: empty a field, a selection or the checked items. Not “easy to understand”. |
| Label | Noun: group on the shopping list. Not a sticker, not a tag. |
| Food | Noun: a single food that can be an ingredient. |
| Tag | Noun: keyword on a recipe. |
| Side | Noun: side dish. |
| Light, Dark | Adjectives: the look of the app. |
| Made | Participle: the dish was cooked. |
| Household | People who cook together, not the housework. |
| Token, Key | A secret sign-in key for devices and programs. |
| Rules | What the dice of the meal plan may pick. |

## Adding a language

1. Copy the files `app/src/main/res/values/strings*.xml` to `values-xx` (or `values-pt-rBR` with a region) and translate them. Leave out texts with `translatable="false"`. Set `language_tag` to your language.
2. Read the comments: they say where a text appears, what its placeholders hold and whether space is tight.
3. Write short, warm and plain, the way friends talk. Use the informal form of address if your language has one and apps commonly use it.
4. Give `<plurals>` every form your language needs.
5. Add the words for hours, minutes and seconds to `TimeWords.kt` if your language is missing there. The abbreviations from `duration_…` have to be among them.
6. Run `python3 werkzeuge/texte-pruefen.py xx`. Everything it lists has to be fixed. `--hinweise` also shows texts that stayed English or became very long.

The phone offers the new language on its own, nothing else has to be registered.
