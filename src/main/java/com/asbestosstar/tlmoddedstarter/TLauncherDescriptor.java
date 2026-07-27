package com.asbestosstar.tlmoddedstarter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Parsed subset of TLauncher's public appConfig.json and repository manifests.
 */
public final class TLauncherDescriptor {
	private final String appVersion;
	private final String mainClass;
	private final List<String> appArguments;
	private final List<String> jvmArguments;
	private final Repo appFileRepo;
	private final Repo appResources;
	private final Repo appDependencies;

	private TLauncherDescriptor(String appVersion, String mainClass, List<String> appArguments,
			List<String> jvmArguments, Repo appFileRepo, Repo appResources, Repo appDependencies) {
		this.appVersion = appVersion;
		this.mainClass = mainClass;
		this.appArguments = appArguments;
		this.jvmArguments = jvmArguments;
		this.appFileRepo = appFileRepo;
		this.appResources = appResources;
		this.appDependencies = appDependencies;
	}

	public static TLauncherDescriptor parse(String json) {
		Map<String, Object> root = MiniJson.object(MiniJson.parse(json));
		return new TLauncherDescriptor(MiniJson.string(root, "appVersion", "unknown"),
				MiniJson.string(root, "mainClass", "org.tlauncher.tlauncher.rmo.TLauncher"),
				stringList(root.get("appArguments")), stringList(root.get("jvmArguments")),
				Repo.parse(root.get("appFileRepo")), Repo.parse(root.get("appResources")),
				Repo.parse(root.get("appDependencies")));
	}

	public String getAppVersion() {
		return appVersion;
	}

	public String getMainClass() {
		return mainClass;
	}

	public List<String> getAppArguments() {
		return appArguments;
	}

	public List<String> getJvmArguments() {
		return jvmArguments;
	}

	public Repo getAppFileRepo() {
		return appFileRepo;
	}

	public Repo getAppResources() {
		return appResources;
	}

	public Repo getAppDependencies() {
		return appDependencies;
	}

	static List<String> stringList(Object raw) {
		List<String> result = new ArrayList<String>();
		for (Object item : MiniJson.array(raw))
			if (item != null)
				result.add(String.valueOf(item));
		return Collections.unmodifiableList(result);
	}

	public static final class Repo {
		private final List<String> repositories;
		private final List<Resource> resources;

		private Repo(List<String> repositories, List<Resource> resources) {
			this.repositories = repositories;
			this.resources = resources;
		}

		public static Repo parse(Object raw) {
			Map<String, Object> map = MiniJson.object(raw);
			List<String> repositories = stringList(map.get("repositories"));
			List<Resource> resources = new ArrayList<Resource>();
			for (Object item : MiniJson.array(map.get("resources")))
				resources.add(Resource.parse(item));
			return new Repo(repositories, Collections.unmodifiableList(resources));
		}

		public List<String> getRepositories() {
			return repositories;
		}

		public List<Resource> getResources() {
			return resources;
		}

		public boolean isEmpty() {
			return resources.isEmpty();
		}
	}

	public static final class Resource {
		private final String sha1;
		private final long size;
		private final String path;
		private final List<String> urls;
		private final String relativeUrl;
		private final boolean executable;
		private final String link;

		private Resource(String sha1, long size, String path, List<String> urls, String relativeUrl, boolean executable,
				String link) {
			this.sha1 = sha1;
			this.size = size;
			this.path = path;
			this.urls = urls;
			this.relativeUrl = relativeUrl;
			this.executable = executable;
			this.link = link;
		}

		static Resource parse(Object raw) {
			Map<String, Object> map = MiniJson.object(raw);
			return new Resource(MiniJson.string(map, "sha1", ""), MiniJson.longValue(map, "size", -1),
					MiniJson.string(map, "path", MiniJson.string(map, "relativeUrl", "")), stringList(map.get("urls")),
					MiniJson.string(map, "relativeUrl", ""), MiniJson.booleanValue(map, "executable", false),
					MiniJson.string(map, "link", ""));
		}

		public String getSha1() {
			return sha1;
		}

		public long getSize() {
			return size;
		}

		public String getPath() {
			return path;
		}

		public List<String> getUrls() {
			return urls;
		}

		public String getRelativeUrl() {
			return relativeUrl;
		}

		public boolean isExecutable() {
			return executable;
		}

		public String getLink() {
			return link;
		}
	}
}
