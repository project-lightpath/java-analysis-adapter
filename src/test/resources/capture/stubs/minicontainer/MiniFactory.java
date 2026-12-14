package minicontainer;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * The test-implemented mini ConfigurableListableBeanFactory: registers
 * beans with their types, dependency edges, and instantiation state per
 * the scenario, so the harness's reflection runs against real semantics
 * (PLAN-258 R2-3).
 */
public final class MiniFactory {

  private final Map<String, Class<?>> types = new LinkedHashMap<>();
  private final Map<String, MiniBeanDefinition> definitions = new LinkedHashMap<>();
  private final Map<String, String[]> dependencies = new LinkedHashMap<>();
  private final Set<String> instantiatedSingletons = new LinkedHashSet<>();

  public void addBean(String name, Class<?> type, boolean singleton, boolean primary,
      String[] dependencies) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, singleton, primary));
    this.dependencies.put(name, dependencies);
    if (singleton) {
      instantiatedSingletons.add(name);
    }
  }

  public void addProducerBean(String name, Class<?> type, String factoryBeanName,
      String factoryMethodName) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        null, factoryBeanName, factoryMethodName, true, false));
    dependencies.put(name, new String[0]);
    instantiatedSingletons.add(name);
  }

  public void addNotInstantiated(String name, Class<?> type) {
    types.put(name, type);
    definitions.put(name, new MiniBeanDefinition(
        type == null ? null : type.getName(), null, null, true, false));
    dependencies.put(name, new String[0]);
  }

  public String[] getBeanDefinitionNames() {
    return definitions.keySet().toArray(new String[0]);
  }

  public MiniBeanDefinition getBeanDefinition(String name) {
    return definitions.get(name);
  }

  public Class<?> getType(String name) {
    return types.get(name);
  }

  public String[] getBeanNamesForType(Class<?> type) {
    if (type == null) {
      return new String[0];
    }
    java.util.List<String> names = new java.util.ArrayList<>();
    for (Map.Entry<String, Class<?>> entry : types.entrySet()) {
      if (entry.getValue() != null && type.isAssignableFrom(entry.getValue())) {
        names.add(entry.getKey());
      }
    }
    return names.toArray(new String[0]);
  }

  public String[] getDependenciesForBean(String name) {
    String[] deps = dependencies.get(name);
    return deps == null ? new String[0] : deps;
  }

  public boolean containsSingleton(String name) {
    return instantiatedSingletons.contains(name);
  }
}
