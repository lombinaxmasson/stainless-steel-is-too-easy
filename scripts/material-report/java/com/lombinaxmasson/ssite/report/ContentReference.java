package com.lombinaxmasson.ssite.report;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.ItemRef;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import com.lombinaxmasson.ssite.media.RecordCatalog;
import gregtech.api.addon.machine.AddonMachineContributor;
import gregtech.api.addon.material.AddonMaterialContributor;
import gregtech.api.addon.recipe.RecipeMachine;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyOutput;
import gregtech.engine.machine.PipeSpec;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** An offline player index built from the declarations and resources used by both loaders. */
final class ContentReference {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String COMMON_RESOURCES = "common/src/main/resources";
    private static final String MACHINE_SERVICE = COMMON_RESOURCES + "/META-INF/services/"
            + AddonMachineContributor.class.getName();
    private static final String MATERIAL_SERVICE = COMMON_RESOURCES + "/META-INF/services/"
            + AddonMaterialContributor.class.getName();
    private static final String MACHINES = "common/src/main/java/com/lombinaxmasson/ssite/machine/SsiteMachines.java";
    private static final String RECIPES = COMMON_RESOURCES + "/data/ssite/recipes";
    private static final Pattern DIRECT_ITEM = Pattern.compile("\\bITEMS\\.register\\(\\s*([^,()]+),");

    private ContentReference() {}

    private record ObjectEntry(String id, String kind, boolean block, String name, String englishName,
                               List<String> details, List<String> recipeMaps, String source) {}
    private record DataRecipe(String id, String source, JsonObject data) {}
    private record MaterialDeclarations(List<?> materials, List<?> formRequests, List<?> prefixes) {}
    private record Reference(MaterialReport.Catalog catalog, List<ObjectEntry> objects,
                             List<DataRecipe> craftingResources, List<DataRecipe> dataPackRemovals,
                             List<?> crucibleRemovals, List<?> smeltingTargetRemovals,
                             MaterialDeclarations materialDeclarations) {}

    static void write(MaterialReport.Catalog catalog, Path repository, Path output) throws Exception {
        List<ObjectEntry> objects = objects(repository, catalog.platform());
        var craftingResources = new ArrayList<DataRecipe>();
        var removals = new ArrayList<DataRecipe>();
        for (String path : resourceNames(repository.resolve(RECIPES))) {
            String source = RECIPES + "/" + path + ".json";
            JsonObject data = MaterialReport.readObject(repository.resolve(source));
            DataRecipe recipe = new DataRecipe("ssite:" + path, source, data);
            String kind = MaterialReport.requiredString(data, "type");
            if (kind.equals("gt6ce:machine_removal")) {
                removals.add(recipe);
            } else {
                craftingResources.add(recipe);
            }
        }
        Set<String> knownCrafting = new TreeSet<>();
        catalog.craftingRecipes().forEach(recipe -> knownCrafting.add(recipe.id()));
        for (DataRecipe recipe : craftingResources) {
            if (!knownCrafting.contains(recipe.id()))
                throw new IOException("Unindexed recipe resource: " + recipe.source());
        }
        var crucibleRemovals = new ArrayList<>();
        var smeltingRemovals = new ArrayList<>();
        var materials = new ArrayList<>();
        var formRequests = new ArrayList<>();
        var prefixes = new ArrayList<>();
        for (var contributor : MaterialReport.contributors(repository, AddonMaterialContributor.class)) {
            crucibleRemovals.addAll(contributor.crucibleRemovals());
            smeltingRemovals.addAll(contributor.smeltingTargetRemovals());
            materials.addAll(contributor.materials());
            formRequests.addAll(contributor.forms());
            prefixes.addAll(contributor.prefixes());
        }
        var reference = new Reference(catalog, objects, craftingResources, removals, crucibleRemovals,
                smeltingRemovals, new MaterialDeclarations(materials, formRequests, prefixes));
        Files.writeString(output.resolve("reference.json"), JSON.toJson(reference) + "\n", StandardCharsets.UTF_8);
        Files.writeString(output.resolve("reference.html"), html(reference, repository, output), StandardCharsets.UTF_8);
        System.out.println("Content reference: " + objects.size() + " objects, "
                + removals.size() + " datapack removals, " + crucibleRemovals.size() + " crucible removals, "
                + smeltingRemovals.size() + " smelting-target removals -> " + output.resolve("reference.html"));
    }

    private static List<ObjectEntry> objects(Path repository, String platform) throws Exception {
        Path commonAssets = repository.resolve(COMMON_RESOURCES + "/assets/ssite");
        Path platformAssets = repository.resolve(platform + "/src/main/resources/assets/ssite");
        var names = new TreeMap<String, ObjectEntry>();
        Map<String, String> chinese = translations(commonAssets, platformAssets, "zh_cn");
        Map<String, String> english = translations(commonAssets, platformAssets, "en_us");
        Set<String> layouts = new TreeSet<>();
        SsiteMachines.controllerLayouts().forEach(layout -> layouts.add(layout.name()));
        for (var machine : SsiteMachines.machineDefinitions()) {
            var casing = machine.casing();
            List<String> details = machineDetails(casing.material(), casing.tier(), machine.energy(),
                    machine.auxiliary(), machine.output());
            details.add(machine.items().size() + " 个物品槽，" + machine.fluids().size() + " 个储罐");
            if (layouts.contains(casing.machineType())) details.add("有结构声明");
            add(names, "ssite:" + casing.id(), "行为机器", true, details,
                    machine.recipeMaps(), MACHINES, chinese, english);
        }
        for (var contributor : MaterialReport.contributors(repository, AddonMachineContributor.class)) {
            String prefix = contributor.addonId() + ":";
            for (var declaration : contributor.addonMachines()) {
                if (!(declaration instanceof RecipeMachine machine))
                    throw new IOException("Unindexed addon machine type: " + declaration.getClass().getName());
                var casing = machine.casing();
                var details = machineDetails(casing.material(), casing.tierSpecified() ? casing.tier() : 1,
                        machine.energy(), machine.auxiliary(), null);
                add(names, prefix + casing.id(), "宿主配方机器", true, details, List.of(machine.recipeMap()),
                        MACHINE_SERVICE, chinese, english);
            }
            for (var part : contributor.layoutParts()) {
                var details = new ArrayList<String>();
                details.add(part.material());
                if (part.slots() != null) details.add(part.slots().count() + " 个物品槽");
                if (part.tanks() != null) details.add(part.tanks().count() + " 个储罐，每罐 " + part.tanks().capacity() + " mB");
                if (part.energyInput() != null) details.add("输入 " + input(part.energyInput()));
                if (part.energy() != null) details.add("输出 " + energyOutput(part.energy()));
                add(names, prefix + part.name(), "结构与功能零件", true, details, List.of(),
                        MACHINE_SERVICE, chinese, english);
            }
            for (var pipe : contributor.fluidPipes()) {
                for (var size : PipeSpec.PipeSize.values()) {
                    String sizeName = size.name().toLowerCase(Locale.ROOT);
                    var details = new ArrayList<>(List.of(pipe.material(), sizeName,
                            "容量等级 " + pipe.baseCapacity() * size.capacityMultiplier()));
                    if (pipe.gasProof()) details.add("气密");
                    if (pipe.acidProof()) details.add("耐酸");
                    if (pipe.plasmaProof()) details.add("抗等离子体");
                    if (pipe.magicProof()) details.add("防魔法");
                    add(names, prefix + "pipe_" + sizeName + "_" + pipe.idSuffix(), "宿主生成管道", true,
                            details, List.of(), MACHINE_SERVICE, chinese, english);
                }
            }
            if (!contributor.itemPipes().isEmpty())
                throw new IOException("Unindexed item-pipe declarations from " + contributor.getClass().getName());
        }
        directItems(repository, platform, names, chinese, english);
        verifyResources(names, commonAssets, platformAssets);
        return List.copyOf(names.values());
    }

    private static Map<String, String> translations(Path commonAssets, Path platformAssets, String language)
            throws IOException {
        Map<String, String> result = new TreeMap<>();
        for (Path assets : List.of(commonAssets, platformAssets)) {
            Path file = assets.resolve("lang/" + language + ".json");
            if (Files.isRegularFile(file)) MaterialReport.readObject(file).entrySet().forEach(entry ->
                    result.put(entry.getKey(), entry.getValue().getAsString()));
        }
        return result;
    }

    private static List<String> machineDetails(String material, int tier, EnergyInput energy,
                                               EnergyInput auxiliary, EnergyOutput output) {
        var details = new ArrayList<>(List.of(material, "等级 " + tier));
        if (energy != null) details.add("输入 " + input(energy));
        if (auxiliary != null) details.add("辅助输入 " + input(auxiliary));
        if (output != null) details.add("输出 " + energyOutput(output));
        return details;
    }

    private static String input(EnergyInput energy) {
        return energy.perTick() + " " + energy.type().name() + "/t（标称）";
    }

    private static String energyOutput(EnergyOutput output) {
        return output.maxSize() + " " + output.type().name() + " × " + output.maxAmount() + " 包/t（上限）";
    }

    private static void directItems(Path repository, String platform, Map<String, ObjectEntry> entries,
                                    Map<String, String> chinese, Map<String, String> english) throws Exception {
        try (var files = Files.walk(repository.resolve(platform + "/src/main/java"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).sorted().toList()) {
                var registrations = DIRECT_ITEM.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (registrations.find()) {
                    String identifier = registrations.group(1).strip();
                    String path;
                    if (identifier.matches("\"[a-z0-9_./-]+\"")) {
                        path = identifier.substring(1, identifier.length() - 1);
                    } else if (identifier.startsWith("RecordCatalog.")) {
                        path = (String) RecordCatalog.class.getField(identifier.substring("RecordCatalog.".length())).get(null);
                    } else {
                        throw new IOException("Unresolved item registration " + identifier + " in " + file);
                    }
                    add(entries, "ssite:" + path, "独立物品", false, List.of(), List.of(),
                            relative(repository, file), chinese, english);
                }
            }
        }
    }

    private static void add(Map<String, ObjectEntry> entries, String id, String kind, boolean block,
                            List<String> details, List<String> maps, String source,
                            Map<String, String> chinese, Map<String, String> english) throws IOException {
        String path = id.replace(':', '.');
        String key = (block ? "block." : "item.") + path;
        String alternate = "item." + path;
        String en = english.getOrDefault(key, english.getOrDefault(alternate, id));
        String zh = chinese.getOrDefault(key, chinese.getOrDefault(alternate, en));
        var entry = new ObjectEntry(id, kind, block, zh, en, List.copyOf(details), List.copyOf(maps), source);
        if (entries.putIfAbsent(id, entry) != null) throw new IOException("Duplicate content ID: " + id);
    }

    private static void verifyResources(Map<String, ObjectEntry> entries, Path common, Path platform) throws IOException {
        for (Path assets : List.of(common, platform)) {
            for (String path : resourceNames(assets.resolve("blockstates"))) {
                ObjectEntry entry = entries.get("ssite:" + path);
                if (entry == null || !entry.block())
                    throw new IOException("Unindexed blockstate: " + assets.resolve("blockstates/" + path + ".json"));
            }
            for (String path : resourceNames(assets.resolve("models/item"))) {
                if (!entries.containsKey("ssite:" + path))
                    throw new IOException("Unindexed item model: " + assets.resolve("models/item/" + path + ".json"));
            }
        }
    }

    private static List<String> resourceNames(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) return List.of();
        try (var files = Files.walk(directory)) {
            return files.filter(path -> Files.isRegularFile(path) && path.toString().endsWith(".json"))
                    .map(path -> relative(directory, path))
                    .map(path -> path.substring(0, path.length() - 5)).sorted().toList();
        }
    }

    private static String relative(Path base, Path file) {
        return base.relativize(file).toString().replace('\\', '/');
    }

    private static String html(Reference reference, Path repository, Path output) {
        MaterialReport.Catalog catalog = reference.catalog();
        var html = new StringBuilder("""
                <!doctype html>
                <html lang="zh-CN"><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <title>SSITE 机器、物品与配方参考</title>
                <style>
                :root{color-scheme:light dark;font:16px/1.55 system-ui,sans-serif}
                body{max-width:94rem;margin:auto;padding:1rem}
                h1{margin:.3rem 0}h2{margin:1.6rem 0 .45rem}
                nav{display:flex;flex-wrap:wrap;gap:1rem}
                .tools{display:flex;flex-wrap:wrap;gap:.65rem;align-items:center;margin:1rem 0}
                input,select{font:inherit;padding:.35rem;max-width:100%}
                .scroll{overflow:auto;border:1px solid color-mix(in srgb,currentColor 25%,transparent)}
                table{width:100%;border-collapse:collapse;text-align:left}
                th,td{padding:.4rem .55rem;border-bottom:1px solid color-mix(in srgb,currentColor 18%,transparent);
                vertical-align:top;overflow-wrap:anywhere}
                td:first-child{min-width:11rem}code{font-size:.88em}small{font-size:.85em}
                ul{margin:0;padding-inline-start:1.1rem}pre{white-space:pre-wrap}
                [hidden]{display:none!important}
                </style><body>
                <h1>SSITE 机器、物品与配方参考</h1>
                """);
        html.append("<p>目标平台 <strong>").append(escape(catalog.platform())).append("</strong>。")
                .append("目录从当前源码声明和打包资源生成。展示行说明设备行为。附属材料的宿主生成形态及条件流体需由实际注册表解析。")
                .append("宿主原生配方、原版方块和其他模组可在游戏内查询。</p>")
                .append("<p>GT6CE 1.0.7 的 <code>gt.recipe.calciner</code> 已有配方表，当前查不到可放置的对应设备。风力、供热和工况设备请查看对应的机器说明。</p>")
                .append("<nav aria-label=\"目录\"><a href=\"#objects\">机器与物品</a><a href=\"#recipes\">配方</a>")
                .append("<a href=\"#materials\">材料与流体</a><a href=\"#removals\">移除规则</a>")
                .append("<a href=\"index.html\">材料用途详情</a><a href=\"reference.json\">完整 JSON</a></nav>");
        html.append("""
                <div class="tools">
                <label>全文搜索 <input type="search" id="query" placeholder="中文名、ID、材料或配方表"></label>
                <label>配方类别 <select id="recipe-kind">
                <option value="">全部</option><option value="machine">机器</option>
                <option value="display">展示</option><option value="crafting">工作台</option>
                <option value="crucible">坩埚</option></select></label>
                <output id="matches" aria-live="polite"></output>
                </div>
                """);
        table(html, "objects", "机器与物品", reference.objects().size(), "名称与 ID", "种类", "属性", "配方表", "来源");
        for (ObjectEntry entry : reference.objects()) {
            html.append("<tr><td><strong>").append(escape(entry.name())).append("</strong><br><code>")
                    .append(escape(entry.id())).append("</code>");
            if (!entry.englishName().equals(entry.name()) && !entry.englishName().equals(entry.id()))
                html.append("<br><small>").append(escape(entry.englishName())).append("</small>");
            html.append("</td>");
            cell(html, entry.kind());
            listCell(html, entry.details());
            listCell(html, entry.recipeMaps());
            sourceCell(html, repository, output, entry.source());
            html.append("</tr>");
        }
        html.append("</tbody></table></div>");
        recipeTable(html, reference, repository, output);
        materialTable(html, catalog);
        removalTable(html, reference, repository, output);
        return html.append("""
                <script>
                const query = document.getElementById('query');
                const kind = document.getElementById('recipe-kind');
                const status = document.getElementById('matches');
                const rows = Array.from(document.querySelectorAll('tbody tr'), row =>
                    [row, row.textContent.toLowerCase()]);
                function update() {
                    const terms = query.value.trim().toLowerCase().split(/\\s+/).filter(Boolean);
                    let visible = 0;
                    for (const [row, content] of rows) {
                        row.hidden = (row.dataset.recipe && kind.value && row.dataset.recipe !== kind.value)
                            || !terms.every(term => content.includes(term));
                        if (!row.hidden) visible++;
                    }
                    status.textContent = visible + ' / ' + rows.length + ' 条';
                }
                query.addEventListener('input', update);
                kind.addEventListener('change', update);
                update();
                </script></body></html>
                """).toString();
    }

    private static void table(StringBuilder html, String id, String title, int count, String... columns) {
        html.append("<h2 id=\"").append(id).append("\">").append(title).append("（").append(count)
                .append("）</h2><div class=\"scroll\"><table><thead><tr>");
        for (String column : columns) html.append("<th scope=\"col\">").append(column).append("</th>");
        html.append("</tr></thead><tbody>");
    }

    private static void recipeTable(StringBuilder html, Reference reference, Path repository, Path output) {
        MaterialReport.Catalog catalog = reference.catalog();
        var materialNames = new TreeMap<String, String>();
        catalog.materials().forEach(row -> materialNames.put(row.name(), row.displayName()));
        table(html, "recipes", "全部附属配方", catalog.recipes().size() + catalog.craftingRecipes().size()
                        + catalog.crucibleRecipes().size(),
                "配方与配方表", "类别", "投入", "产出", "耗时、能量与条件", "来源");
        for (RecipeDeclaration recipe : catalog.recipes()) {
            var inputs = new ArrayList<String>();
            for (int i = 0; i < recipe.itemInputs().size(); i++) {
                String item = item(recipe.itemInputs().get(i), materialNames);
                inputs.add(recipe.keptInputs().contains(i) ? item + "（保留）" : item);
            }
            recipe.fluidInputs().forEach(fluid -> inputs.add(fluid(fluid, materialNames)));
            var outputs = new ArrayList<String>();
            for (int i = 0; i < recipe.itemOutputs().size(); i++) {
                String item = item(recipe.itemOutputs().get(i), materialNames);
                outputs.add(i >= recipe.outputChances().size() ? item
                        : item + "（概率 " + recipe.outputChances().get(i) + "/10000）");
            }
            recipe.fluidOutputs().forEach(fluid -> outputs.add(fluid(fluid, materialNames)));
            var details = new ArrayList<>(List.of(recipe.duration() + " t",
                    recipe.perTick() + " 每 tick（配方表单位）"));
            for (var fluids : recipe.distinctFluids())
                details.add("条件：流体 " + fluids.first() + " 和 " + fluids.second() + " 均存在且身份不同");
            String source = recipe.source().file() + (recipe.source().line() > 0 ? "#L" + recipe.source().line() : "");
            recipeRow(html, recipe.displayOnly() ? "display" : "machine", recipe.label(), recipe.map(),
                    recipe.displayOnly() ? "展示" : "机器", inputs, outputs, details, repository, output, source);
        }
        Map<String, DataRecipe> resources = new TreeMap<>();
        reference.craftingResources().forEach(recipe -> resources.put(recipe.id(), recipe));
        for (var recipe : catalog.craftingRecipes()) {
            var inputs = recipe.inputs().stream()
                    .map(input -> String.join(" 或 ", input.alternatives()) + " × " + input.count()).toList();
            JsonObject data = resources.get(recipe.id()).data();
            var details = new ArrayList<String>();
            if (data.has("pattern")) {
                for (var line : data.getAsJsonArray("pattern"))
                    details.add("[" + line.getAsString().replace(' ', '·') + "]");
                data.getAsJsonObject("key").entrySet().stream().sorted(Map.Entry.comparingByKey())
                        .forEach(entry -> details.add(entry.getKey() + " = " + compact(entry.getValue())));
            }
            recipeRow(html, "crafting", recipe.id(), recipe.type(), "工作台", inputs,
                    List.of(recipe.output() + " × " + recipe.count()), details, repository, output, recipe.source());
        }
        for (var recipe : catalog.crucibleRecipes()) {
            var inputs = recipe.parts().stream().map(part -> material(part.material(), materialNames)
                    + " × " + part.ratio()).toList();
            recipeRow(html, "crucible", recipe.output(), "坩埚合金", "坩埚", inputs,
                    List.of(material(recipe.output(), materialNames) + " × " + recipe.yield()),
                    List.of("数值为配比"), repository, output, MATERIAL_SERVICE);
        }
        html.append("</tbody></table></div>");
    }

    private static String compact(com.google.gson.JsonElement ingredient) {
        if (ingredient.isJsonArray()) {
            var choices = new ArrayList<String>();
            for (var choice : ingredient.getAsJsonArray()) choices.add(compact(choice));
            return String.join(" 或 ", choices);
        }
        JsonObject object = ingredient.getAsJsonObject();
        return object.has("tag") ? "#" + object.get("tag").getAsString() : object.get("item").getAsString();
    }

    private static void recipeRow(StringBuilder html, String kind, String id, String map, String type,
                                  List<String> inputs, List<String> outputs, List<String> details,
                                  Path repository, Path output, String source) {
        html.append("<tr data-recipe=\"").append(kind).append("\"><td><strong>").append(escape(id))
                .append("</strong><br><code>").append(escape(map)).append("</code></td>");
        cell(html, type);
        listCell(html, inputs);
        listCell(html, outputs);
        listCell(html, details);
        sourceCell(html, repository, output, source);
        html.append("</tr>");
    }

    private static String item(ItemRef item, Map<String, String> names) {
        String label = switch (item.kind()) {
            case MATERIAL -> item.prefix() + " " + material(item.material(), names);
            case VANILLA -> material(item.itemId(), names);
            case SELECTOR -> "选择器 " + item.selector();
        };
        return label + " × " + item.count();
    }

    private static String fluid(RecipeDeclaration.FluidRef fluid, Map<String, String> names) {
        String field = fluid.field();
        String suffix = field.replaceFirst("^Gen(?:Gas|Liquid)_", "");
        String label = names.getOrDefault(suffix, names.getOrDefault(field, field));
        return (label.equals(field) ? field : label + "（" + field + "）") + " × " + fluid.amount() + " mB";
    }

    private static String material(String id, Map<String, String> names) {
        String name = names.getOrDefault(id, id);
        return id.equals(name) ? id : name + "（" + id + "）";
    }

    private static void materialTable(StringBuilder html, MaterialReport.Catalog catalog) {
        table(html, "materials", "材料、流体和物品引用", catalog.materials().size(),
                "名称与标识", "来源", "形态或用途", "配方关联");
        for (var row : catalog.materials()) {
            html.append("<tr><td><strong>").append(escape(row.displayName())).append("</strong><br><code>")
                    .append(escape(row.name())).append("</code></td>");
            cell(html, row.origin());
            var forms = new ArrayList<>(row.forms());
            forms.addAll(row.capabilities());
            listCell(html, forms);
            cell(html, row.producers().size() + " 个产出，" + row.uses().size() + " 个输入引用");
            html.append("</tr>");
        }
        html.append("</tbody></table></div>");
    }

    private static void removalTable(StringBuilder html, Reference reference, Path repository, Path output) {
        table(html, "removals", "配方与成型目标移除规则", reference.dataPackRemovals().size()
                + reference.crucibleRemovals().size() + reference.smeltingTargetRemovals().size(),
                "规则", "条件", "来源");
        for (DataRecipe removal : reference.dataPackRemovals()) {
            html.append("<tr>");
            cell(html, removal.id());
            html.append("<td><pre>").append(escape(JSON.toJson(removal.data()))).append("</pre></td>");
            sourceCell(html, repository, output, removal.source());
            html.append("</tr>");
        }
        for (Object removal : reference.crucibleRemovals())
            materialRemoval(html, "坩埚合金", removal, repository, output);
        for (Object removal : reference.smeltingTargetRemovals())
            materialRemoval(html, "坩埚熔炼目标", removal, repository, output);
        html.append("</tbody></table></div>");
    }

    private static void materialRemoval(StringBuilder html, String label, Object removal, Path repository, Path output) {
        html.append("<tr>");
        cell(html, label);
        html.append("<td><pre>").append(escape(JSON.toJson(removal))).append("</pre></td>");
        sourceCell(html, repository, output, MATERIAL_SERVICE);
        html.append("</tr>");
    }

    private static void cell(StringBuilder html, String text) {
        html.append("<td>").append(escape(text)).append("</td>");
    }

    private static void listCell(StringBuilder html, List<String> lines) {
        html.append("<td>");
        if (!lines.isEmpty()) {
            html.append("<ul>");
            for (String line : lines) html.append("<li>").append(escape(line)).append("</li>");
            html.append("</ul>");
        }
        html.append("</td>");
    }

    private static void sourceCell(StringBuilder html, Path repository, Path output, String source) {
        String[] parts = source.split("#", 2);
        String path = relative(output, repository.resolve(parts[0]));
        if (parts.length == 2) path += "#" + parts[1];
        html.append("<td><a href=\"").append(escape(path)).append("\">")
                .append(escape(Path.of(parts[0]).getFileName().toString()))
                .append(parts.length == 2 ? ":" + escape(parts[1].substring(1)) : "").append("</a></td>");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
