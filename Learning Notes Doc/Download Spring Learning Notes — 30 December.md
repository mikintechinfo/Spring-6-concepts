# Spring Learning Notes — 30 December 2026

*Personal study journal based on our Pro Spring 6 discussions. These notes focus on the bean naming, scope, lookup injection, and provider concepts we explored.*

## 1. Why bean names matter

Every Spring bean definition has a unique primary name within its bean factory. Additional aliases can identify the same definition. Bean **name** is not the same thing as bean **type** or object **instance**.

```java
@Component
class PaymentServiceImpl { }
// Default bean name: paymentServiceImpl
```

Spring usually applies JavaBeans-style decapitalization to the class's simple name. You correctly confirmed the lowercase `p`.

For a factory method, the default name comes from the **method**:

```java
@Configuration
class AppConfig {
    @Bean
    PaymentServiceImpl paymentProcessor() {
        return new PaymentServiceImpl();
    }
}
// Bean name: paymentProcessor
```

Explicit naming overrides the default:

```java
@Component("paymentProcessor")
class PaymentServiceImpl { }

@Bean("paymentProcessor")
PaymentServiceImpl createService() { return new PaymentServiceImpl(); }
```

**Important:** Do not register both declarations above under the same name in one configuration unless you deliberately manage the conflict.

## 2. Multiple beans of the same type

```java
@Component
class SimpleBean { }

@Configuration
@ComponentScan
class BeanNamingCfg {
    @Bean
    SimpleBean anotherSimpleBean() {
        return new SimpleBean();
    }
}
```

This can register two distinct beans of type `SimpleBean`:

- `simpleBean` via component scanning
- `anotherSimpleBean` via `@Bean`

Both are singleton-scoped by default, but they are **different objects** because they have separate bean definitions and each factory creates an object.

```java
ctx.getBean(SimpleBean.class);
```

If there is no uniquely resolvable candidate, this throws `NoUniqueBeanDefinitionException`, not because multiple beans of one type are forbidden, but because a single-bean lookup is ambiguous.

Use the bean name to choose one:

```java
SimpleBean bean = ctx.getBean("simpleBean", SimpleBean.class);
```

Or retrieve all:

```java
Map<String, SimpleBean> beans = ctx.getBeansOfType(SimpleBean.class);
beans.forEach((name, bean) -> System.out.println(name));
```

The map keys are bean names and the values are bean instances.

## 3. Explicit bean names and aliases

```java
@Configuration
class AppConfig {
    @Bean({"paymentService", "paymentProcessor", "processor"})
    PaymentServiceImpl createPaymentService() {
        return new PaymentServiceImpl();
    }
}
```

This declares **one bean definition** with:

- Primary name: `paymentService`
- Aliases: `paymentProcessor`, `processor`

The aliases do not create additional bean definitions. You answered **B** correctly: for a singleton, all three names retrieve the same object.

```java
Object p1 = ctx.getBean("paymentService");
Object p2 = ctx.getBean("paymentProcessor");
Object p3 = ctx.getBean("processor");

System.out.println(p1 == p2); // true for singleton
System.out.println(p2 == p3); // true for singleton
```

Inspect aliases with:

```java
String[] aliases = ctx.getAliases("paymentService");
```

`@Bean(name = {"paymentService", "paymentProcessor", "processor"})` and `@Bean(value = {...})` are equivalent ways to supply these names.

## 4. ⭐ IMPORTANT: Aliases and prototype scope

Your excellent follow-up question was whether the aliases still return the same object if the bean is prototype-scoped.

**Answer: No. Aliases identify the same bean definition, but prototype scope creates a new instance for each separate container lookup.**

```java
@Configuration
class AppConfig {
    @Bean({"paymentService", "paymentProcessor", "processor"})
    @Scope("prototype")
    PaymentServiceImpl createPaymentService() {
        return new PaymentServiceImpl();
    }
}
```

Now:

```java
Object p1 = ctx.getBean("paymentService");
Object p2 = ctx.getBean("paymentProcessor");
Object p3 = ctx.getBean("processor");

System.out.println(p1 == p2); // false
System.out.println(p2 == p3); // false
```

Even repeated lookups using the **same name** produce new prototype instances:

```java
ctx.getBean("paymentService") == ctx.getBean("paymentService") // false
```

| Concept | What it controls |
|---|---|
| Bean definition | How Spring creates/manages the bean |
| Primary name | Main identifier of the definition |
| Alias | Another identifier for the same definition |
| Singleton scope | Reuse one instance per definition/container |
| Prototype scope | Create a new instance per container request |

**Memory aid:** *Names tell Spring which definition; scope tells Spring which instance.*

## 5. Lookup Method Injection (`@Lookup`)

We also connected bean scope with the earlier `LockOpener`/`KeyHelper` example.

A singleton that directly constructor-injects a prototype stores the instance resolved **during its own construction**. It does not automatically get a new one on each method call.

```java
@Component("keyHelper")
@Scope("prototype")
class KeyHelper {
    void open() { }
}

@Component
abstract class LockOpener {
    @Lookup("keyHelper")
    protected abstract KeyHelper getKeyHelper();

    void openLock() {
        getKeyHelper().open();
    }
}
```

Spring creates a subclass that overrides the lookup method. Each invocation resolves the named bean. Since `KeyHelper` is prototype-scoped, each invocation gets a fresh instance.

`@Lookup` can coexist with constructor injection for other dependencies. It does **not** automatically guarantee a new object if the target bean is singleton-scoped.

## 6. `ObjectProvider<T>` as an alternative

`ObjectProvider<T>` lets a singleton request a dependency on demand without an abstract lookup method:

```java
@Service
class PaymentService {
    private final ObjectProvider<PaymentValidator> provider;

    PaymentService(ObjectProvider<PaymentValidator> provider) {
        this.provider = provider;
    }

    void processPayment() {
        PaymentValidator validator = provider.getObject();
        validator.validate();
    }
}
```

If `PaymentValidator` is prototype-scoped, each `getObject()` call obtains a new instance. If singleton-scoped, repeated calls normally return the same instance.

Useful methods:

- `getObject()` for a required bean.
- `getIfAvailable()` for optional availability.
- `getIfUnique()` when you only want a uniquely resolvable candidate.
- `stream()` for all matching candidates.
- `getObject(args)` for explicit runtime construction arguments, especially prototypes.

**Design advice:** A stateless validator that accepts payment data as method arguments can often remain singleton-scoped; don't use prototype scope unless separate object state is genuinely required.

## 7. Infrastructure beans and custom naming

`ctx.getBeanDefinitionNames()` shows bean definition names, including Spring infrastructure beans (for annotation processing, autowiring, event handling, etc.) as well as application beans.

A `@Configuration` class is itself a managed component. Spring can customize scanned-component names with:

```java
@ComponentScan(nameGenerator = MyBeanNameGenerator.class)
```

The custom generator applies to the relevant component scan, not necessarily to a configuration class registered directly before scanning. The book's random-UUID name generator demonstrates extensibility, but stable names are normally easier to maintain.

## 8. Quick self-check

1. What is the default name of `@Component class PaymentServiceImpl`? **`paymentServiceImpl`**.
2. What is the default name of `@Bean PaymentServiceImpl paymentProcessor()`? **`paymentProcessor`**.
3. Are two beans of type `SimpleBean` allowed? **Yes**, provided they are distinct bean definitions; type-only resolution can be ambiguous.
4. Do three aliases create three beans? **No**, they identify one definition.
5. Do aliases return the same object for a singleton? **Yes**.
6. Do separate alias lookups return the same object for a prototype? **No**.
7. Does `@Lookup` itself create prototype scope? **No**, it retrieves according to the target bean's configured scope.
8. Why use `ObjectProvider`? **To request a dependency when needed rather than storing a directly injected instance.**

---
**Main lesson of the day:** Keep four concepts separate: **bean type, bean name/aliases, bean definition, and bean scope**. The first two help identify a bean; the definition tells Spring how to build it; the scope determines whether a lookup returns an existing instance or creates another.
