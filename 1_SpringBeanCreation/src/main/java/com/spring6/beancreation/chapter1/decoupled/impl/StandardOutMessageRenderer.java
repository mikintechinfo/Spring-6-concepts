package com.spring6.beancreation.chapter1.decoupled.impl;

import com.spring6.beancreation.chapter1.decoupled.MessageProvider;
import com.spring6.beancreation.chapter1.decoupled.MessageRenderer;

import static java.lang.System.*;

public class StandardOutMessageRenderer implements MessageRenderer {

	private MessageProvider messageProvider;

	public StandardOutMessageRenderer(){
		out.println(" --> StandardOutMessageRenderer: constructor called");
	}

	@Override
	public void render() {
		if (messageProvider == null) {
			throw new RuntimeException(
					"You must set the property messageProvider of class:"
							+ StandardOutMessageRenderer.class.getName());
		}
		out.println("providing message in below line from impl.decoupled.com.spring6.beancreation.chapter1.StandardOutMessageRenderer implements MessageRenderer");
		out.println(messageProvider.getMessage());
	}

	@Override
	public void setMessageProvider(MessageProvider provider) {
		out.println(" --> StandardOutMessageRenderer: setting the provider");
		this.messageProvider = provider;
	}

	@Override
	public MessageProvider getMessageProvider() {
		return this.messageProvider;
	}
}
