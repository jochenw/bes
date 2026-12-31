package com.github.jochenw.bes.core.api;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.sql.DataSource;

import org.codeberg.gonnagle.afw.core.app.Application;
import org.codeberg.gonnagle.afw.core.log.ILog.Level;
import org.codeberg.gonnagle.afw.core.log.ILogFactory;
import org.codeberg.gonnagle.afw.core.props.IPropertyFactory;
import org.codeberg.gonnagle.afw.di.api.IComponentFactory;
import org.codeberg.gonnagle.afw.di.api.IComponentFactory.IModule;

import com.github.jochenw.bes.core.api.IBesModel.IBesJobsController;
import com.github.jochenw.bes.core.api.IBesModel.IBesUsersController;
import com.github.jochenw.bes.core.impl.ConnectionProviderFactory;
import com.github.jochenw.bes.core.impl.ConnectionProviderFactory.IConnectionProvider;
import com.github.jochenw.bes.core.impl.DbInitializer;
import com.github.jochenw.bes.core.impl.DefaultBesModel;
import com.github.jochenw.bes.core.impl.MariaDbJobsController;
import com.github.jochenw.bes.core.impl.MariadbUsersController;

public class BesCore {
	private static final BesCore INSTANCE = new BesCore();
	public static final BesCore getInstance() { return INSTANCE; }

	private boolean initialized;
	private Application application;

	public synchronized void init(IModule pModule, String... pUris) {
		if (initialized) {
			throw new IllegalStateException("The application has already been initialized.");
		}
		final List<String> uriList = new ArrayList<>();
		uriList.add("bes-factory.properties");
		uriList.add("bes.properties?");
		if (pUris != null) {
			uriList.addAll(Arrays.asList(pUris));
		}
		final String[] uriArray = uriList.toArray(new String[uriList.size()]);
		application = Application.of(MODULE.extend(pModule), Level.TRACE, uriArray);
	}
	protected synchronized void assertInitialized() {
		if (!initialized) {
			throw new IllegalStateException("The application has not been initialized.");
		}
	}

	public IComponentFactory getCf() { return application.getComponentFactory(); }
	public ILogFactory getLf() { return application.getLogFactory(); }
	public IPropertyFactory getPf() { return application.getPropertyFactory(); }
	
	public static final IModule MODULE = (b) -> {
		b.bindInst(BesCore.class, getInstance());
		b.bind(IBesModel.class, DefaultBesModel.class);
		b.bind(IBesUsersController.class, MariadbUsersController.class);
		b.bind(IBesJobsController.class, MariaDbJobsController.class);
		b.bind(ConnectionProviderFactory.class);
		b.bindFunc(IConnectionProvider.class, (cf) -> cf.requireInstance(ConnectionProviderFactory.class).getConnectionProvider());
		b.bind(DbInitializer.class).asEagerSingleton();
	};
}
