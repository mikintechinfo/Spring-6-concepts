# Spring Learning Notes — 31 December 2026 to 1 January 2027

**Scope:** Yesterday morning through this morning only. These notes deliberately exclude the earlier 30 December material. Based on our recent *Pro Spring 6* discussions, the focus is bean names and aliases, `@AliasFor`, singleton versus prototype instantiation, and object equality.

## 1. Beans declared using `@Bean` are named after their methods

```java
@Configuration
class BeanNamingCfg {
    @Bean
    SimpleBean anotherSimpleBean() {
        return new SimpleBean();
    }
}
```

Unless explicitly named, the bean is called **`anotherSimpleBean`**, not `simpleBean`. By contrast, component scanning a class annotated with `@Component` normally uses the decapitalized class name.

```java
@Component
class SimpleBean { }
// Default component bean name: simpleBean
```

If both declarations are active, Spring can register **two different singleton bean definitions** of the same Java type:

- `simpleBean` (component scanning)
- `anotherSimpleBean` (`@Bean` factory method)

They are two separate instances in this example, even though both are singleton-scoped. Singleton scope applies **per bean definition per container**, not per Java class.

## 2. Multiple beans of the same type

```java
ctx.getBean(SimpleBean.class);
```

When both beans exist and no unique candidate can be chosen, this raises `NoUniqueBeanDefinitionException`. Multiple beans of one type are legal; the issue is ambiguity in a **single-bean** lookup.

Select one by name:

```java
SimpleBean bean = ctx.getBean("simpleBean", SimpleBean.class);
```

Or retrieve them all:

```java
Map<String, SimpleBean> beans = ctx.getBeansOfType(SimpleBean.class);
beans.forEach((name, bean) -> System.out.println(name));
```

The map keys are bean names. The book's prose referring to `getBeansOfType(String.class)` in this example is a typo; `SimpleBean.class` is the intended type.

## 3. Explicit bean names and aliases

```java
@Bean({"simpleBeanThree", "three", "numero_tres"})
SimpleBean simpleBean3() {
    return new SimpleBean();
}
```

- Primary bean name: `simpleBeanThree`
- Aliases: `three`, `numero_tres`
- Bean definitions: **one**

These names identify the same definition. You can inspect aliases:

```java
String[] aliases = ctx.getAliases("simpleBeanThree");
```

### Important: Multiple aliases are not multiple beans

```java
@Bean({"paymentService", "paymentProcessor", "processor"})
PaymentServiceImpl createPaymentService() {
    return new PaymentServiceImpl();
}
```

For the default singleton scope:

```java
Object a = ctx.getBean("paymentService");
Object b = ctx.getBean("paymentProcessor");
Object c = ctx.getBean("processor");

System.out.println(a == b); // true
System.out.println(b == c); // true
```

You correctly answered **B**: one object, with several names for the same definition.

## 4. ⭐ Important: What changes for a prototype bean?

You asked whether aliases would still return the same object for prototype scope.

```java
@Bean({"paymentService", "paymentProcessor", "processor"})
@Scope("prototype")
PaymentServiceImpl createPaymentService() {
    return new PaymentServiceImpl();
}
```

Now each separate `getBean()` request creates a new instance:

```java
Object a = ctx.getBean("paymentService");
Object b = ctx.getBean("paymentProcessor");
System.out.println(a == b); // false
```

Even repeated requests using the **same** name return different prototype objects.

**Remember:** Aliases select a **bean definition**. Scope controls whether Spring reuses an **object instance**.

## 5. `@AliasFor`: a different kind of alias

Bean aliases and annotation-attribute aliases are **not the same concept**.

`@AliasFor` tells Spring that two annotation attributes represent equivalent configuration values. For example, these are alternative forms:

```java
@Bean(name = "paymentService")
@Bean(value = "paymentService")
@Bean("paymentService")
```

Use **one** of these on a method, not all three together. The `name` and `value` attributes are aliases.

Conceptually:

```java
public @interface Bean {
    @AliasFor("name")
    String[] value() default {};

    @AliasFor("value")
    String[] name() default {};
}
```

### Aliasing an attribute from a meta-annotation

```java
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Award {
    String[] prize() default {};
}

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Award
public @interface Trophy {
    @AliasFor(annotation = Award.class, attribute = "prize")
    String[] name() default {};
}
```

Usage:

```java
@Trophy(name = {"grammy", "platinum disk"})
class Singer { }
```

Spring's **merged annotation processing** treats `Trophy.name` as an override of `Award.prize`. Ordinary Java reflection does not implement this alias mapping automatically.

**Book correction:** The pasted sample targeted `attribute = "value"`, but `Award` defines `prize`, not `value`. The alias target must be `"prize"`. The book's blanket restriction on stereotype-annotation aliasing is also too broad for modern Spring; valid composed annotations can use `@AliasFor` subject to Spring's rules.

## 6. Java Singleton pattern versus Spring singleton scope

### Traditional Java Singleton pattern

```java
public final class PaymentService {
    private static final PaymentService INSTANCE = new PaymentService();

    private PaymentService() { }

    public static PaymentService getInstance() {
        return INSTANCE;
    }
}
```

Callers must know about `PaymentService.getInstance()`. That static access can make replacing the implementation with a mock harder.

### Spring singleton scope

```java
@Service
class PaymentServiceImpl implements PaymentService { /* ... */ }

@RestController
class PaymentController {
    private final PaymentService service;

    PaymentController(PaymentService service) {
        this.service = service;
    }
}
```

Spring creates and injects the singleton. The controller depends on the `PaymentService` interface, not a static `getInstance()` call.

### ⭐ Important distinction

**Spring singleton means one instance per bean definition per container, not necessarily one instance in the entire JVM.** Two independently created application contexts can each own a singleton of the same type.

## 7. Prototype instantiation mode

```java
@Component("paymentValidator")
@Scope("prototype")
class PaymentValidator { }
```

```java
PaymentValidator v1 = ctx.getBean(PaymentValidator.class);
PaymentValidator v2 = ctx.getBean(PaymentValidator.class);
System.out.println(v1 == v2); // false
```

Without `@Scope("prototype")`, singleton is the default and these lookups normally return the same object.

Changing scope does not automatically change how an existing singleton uses an injected dependency: a prototype injected into a singleton constructor is obtained once and stored. If the singleton needs a fresh instance for every operation, `ObjectProvider<PaymentValidator>` or `@Lookup` can request one on demand.

## 8. ⭐ Important: `==` versus `equals()`

The book compares two prototype `Singer` objects using `==` and `equals()`. Both comparisons can be false if the class inherits identity-based `Object.equals()`.

But two separate objects can be **logically equal** when `equals()` is overridden:

```java
@Component
@Scope("prototype")
class PaymentValidator {
    private final String provider = "VISA";

    @Override
    public boolean equals(Object other) {
        return other instanceof PaymentValidator validator
                && provider.equals(validator.provider);
    }

    @Override
    public int hashCode() {
        return provider.hashCode();
    }
}
```

```java
PaymentValidator v1 = ctx.getBean(PaymentValidator.class);
PaymentValidator v2 = ctx.getBean(PaymentValidator.class);

System.out.println(v1 == v2);      // false
System.out.println(v1.equals(v2)); // true
```

You correctly answered **C**:

- `==` compares **object identity**.
- `equals()` compares **logical equality according to the implementation**.
- Prototype scope controls creation, not value equality.
- Override `hashCode()` consistently when overriding `equals()`.

## 9. Main lessons to remember

1. `@Component` normally derives the bean name from the class; `@Bean` from the method.
2. Two bean definitions may have the same Java type but different names and instances.
3. `getBean(Type.class)` requires a uniquely resolvable bean; `getBeansOfType(Type.class)` returns a map.
4. Aliases add names to one bean definition, not more definitions.
5. **Singleton aliases return the same instance; prototype lookups return new instances.**
6. `@AliasFor` concerns annotation attributes, not bean-name aliases.
7. Spring singleton scope differs from the traditional Java Singleton design pattern.
8. Spring singleton is per bean definition and container.
9. `==` and `equals()` answer different questions.
10. Changing a bean to prototype does not reinject it on every use by an existing singleton.

## Revision questions

- What is the difference between `@Bean("foo")` and `@Bean({"foo", "bar"})`?
- Why can `getBean(SimpleBean.class)` fail even though both beans exist?
- What do two different aliases return when their bean is singleton-scoped? Prototype-scoped?
- What does `@AliasFor` change: a bean name or an annotation attribute?
- Why can two prototype objects be different by `==` but equal by `equals()`?
- Why does changing a dependency to prototype not automatically refresh it inside a singleton?

---
**Core insight:** Keep **bean definition**, **name/aliases**, **scope**, and **object identity/equality** separate. That makes Spring's behavior predictable.
