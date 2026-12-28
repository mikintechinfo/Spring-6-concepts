package com.spring6.beancreation.chapter1;

import com.spring6.beancreation.chapter1.annotated.HelloWorldConfiguration;
import com.spring6.beancreation.chapter1.decoupled.MessageRenderer;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

public class HelloWorldSpringDIFromAnnotation {

	public static void main(String... args) {
		System.out.println("main method started and about to load all spring beans");
		System.out.println("--------------------------Bean loading Started--------------------------------------");
		ApplicationContext ctx = new AnnotationConfigApplicationContext(HelloWorldConfiguration.class);
		System.out.println("--------------------------Bean loading Finshied--------------------------------------");
		MessageRenderer mr = ctx.getBean("renderer", MessageRenderer.class);
		System.out.println("-------------------MessageRender method call Started------------------");
		mr.render();
		System.out.println("-------------------MessageRender method call ended------------------");
	}
}
