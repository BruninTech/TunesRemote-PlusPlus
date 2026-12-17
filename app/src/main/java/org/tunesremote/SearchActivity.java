/*
    TunesRemote++ - https://github.com/BruninTech/TunesRemote-PlusPlus
    
    Copyright (C) 2008 Jeffrey Sharkey, http://jsharkey.org/
    Copyright (C) 2010 TunesRemote+, http://code.google.com/p/tunesremote-plus/
    Copyright (C) 2026 BruninTech, https://github.com/BruninTech/TunesRemote-PlusPlus
    
    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.
    
    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.
    
    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
    
    The Initial Developer of the Original Code is Jeffrey Sharkey.
    Portions created by Jeffrey Sharkey are
    Copyright (C) 2008. Jeffrey Sharkey, http://jsharkey.org/
    All Rights Reserved.
 */

package org.tunesremote;

import android.app.Activity;
import android.app.SearchManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.provider.SearchRecentSuggestions;
import android.util.Log;
import android.util.SparseArray;
import android.view.*;
import android.view.MenuItem.OnMenuItemClickListener;
import android.widget.*;
import android.widget.AbsListView.OnScrollListener;
import android.widget.AdapterView.OnItemClickListener;
import org.tunesremote.daap.Library;
import org.tunesremote.daap.RequestHelper;
import org.tunesremote.daap.Response;
import org.tunesremote.daap.Session;
import org.tunesremote.util.RecentProvider;
import org.tunesremote.util.ThreadExecutor;

import java.lang.ref.SoftReference;
import java.util.LinkedList;
import java.util.List;

public class SearchActivity extends Activity {

	public final static String TAG = SearchActivity.class.toString();
	public final static int FORCE_TOP = 2, REMOVE_FOOTER = 3,
			NO_RESULTS_FOUND = 4;

	protected BackendService backend;
	protected Session session;
	protected Library library;
	protected String query;
	protected ListView list;
	protected SearchAdapter adapter;
	protected Bitmap blank;
	private final Handler mainHandler = new Handler(Looper.getMainLooper());

	public ServiceConnection connection = new ServiceConnection() {
		public void onServiceConnected(ComponentName className,
		                               final IBinder service) {
			ThreadExecutor.runTask(new Runnable() {

				public void run() {
					try {
						backend = ((BackendService.BackendBinder) service)
								.getService();
						session = backend.getSession();

						if (session == null)
							return;

						// begin search now that we have a backend
						library = new Library(session);

						adapter = new SearchAdapter(SearchActivity.this,
								library, query);
						adapter.triggerPage();

						list.setOnScrollListener(adapter);
						list.addFooterView(adapter.footerView, null, false);
						list.setAdapter(adapter);
					} catch (Exception e) {
						Log.e(TAG, "onServiceConnected:" + e.getMessage());
					}
				}

			});

		}

		public void onServiceDisconnected(ComponentName className) {
			backend = null;
			session = null;

		}
	};

	public Handler resultsUpdated = new Handler() {
		@Override
		public void handleMessage(Message msg) {
			Log.d(TAG, String.format("MSG: % d", msg.what));
			if (list == null || adapter == null) {
				return;
			}

			switch (msg.what) {
				case FORCE_TOP:
					list.setSelection(0);
					break;
				case REMOVE_FOOTER:
					list.removeFooterView(adapter.footerView);
					list.requestLayout();
					break;
				case NO_RESULTS_FOUND:
					TextView txtFetch = (TextView) adapter.footerView
							.findViewById(R.id.fetchText);
					txtFetch.setText(R.string.search_empty);
					ProgressBar progressView = (ProgressBar) adapter.footerView
							.findViewById(R.id.fetchProgress);
					progressView.setVisibility(View.INVISIBLE);
					adapter.footerView.requestLayout();
					break;
				default:
					break;
			}
			adapter.notifyDataSetChanged();
		}
	};

	@Override
	public void onStart() {
		super.onStart();
		this.bindService(new Intent(this, BackendService.class), connection,
				Context.BIND_AUTO_CREATE);

	}

	@Override
	public void onStop() {
		super.onStop();
		try {
			this.unbindService(connection);
			if (adapter != null) {
				synchronized (adapter.scrollWait) {
					adapter.scrolling = false;
					adapter.scrollWait.notifyAll();
				}
			}
		} catch (Exception e) {
			Log.e(TAG, "SearchActivity OnStop Exception:" + e.getMessage());
		}

	}

	@Override
	public void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.gen_list);

		this.list = (ListView) this.findViewById(android.R.id.list);
		this.query = this.getIntent().getStringExtra(SearchManager.QUERY);

		// store search in recent history
		SearchRecentSuggestions suggestions = new SearchRecentSuggestions(this,
				RecentProvider.AUTHORITY, RecentProvider.MODE);
		suggestions.saveRecentQuery(query, null);

		this.blank = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);

		this.registerForContextMenu(this.list);

		// perform search based on incoming string
		// also have an adapter that paginates results
		this.list.setOnItemClickListener(new OnItemClickListener() {
			public void onItemClick(AdapterView<?> parent, View view,
			                        int position, long id) {
				// launch off event to play this search result
				if (session != null)
					session.controlPlaySearch(query, position);
				setResult(RESULT_OK);
				finish();
			}
		});

	}

	@Override
	public void onCreateContextMenu(ContextMenu menu, View v,
	                                ContextMenu.ContextMenuInfo menuInfo) {

		try {
			final AdapterView.AdapterContextMenuInfo info = (AdapterView.AdapterContextMenuInfo) menuInfo;
			// create context menu to play entire artist
			final Response resp = (Response) adapter.getItem(info.position);
			menu.setHeaderTitle(resp.getString("minm"));
			final String artistName = resp.getString("asar");
			final String trackid = resp.getNumberString("miid");

			final MenuItem play = menu.add(R.string.search_menu_play_found);
			play.setOnMenuItemClickListener(new OnMenuItemClickListener() {
				public boolean onMenuItemClick(MenuItem item) {
					session.controlPlaySearch(query, info.position);
					setResult(RESULT_OK);
					finish();
					return true;
				}
			});

			final MenuItem openArtist = menu
					.add(R.string.search_menu_open_artist);
			openArtist
					.setOnMenuItemClickListener(new OnMenuItemClickListener() {
						public boolean onMenuItemClick(MenuItem item) {
							Intent intent = new Intent(SearchActivity.this,
									AlbumsActivity.class);
							intent.putExtra(Intent.EXTRA_TITLE, artistName);
							SearchActivity.this.startActivity(intent);
							return true;
						}
					});

			final MenuItem queue = menu.add(R.string.tracks_menu_queue);
			queue.setOnMenuItemClickListener(new OnMenuItemClickListener() {
				public boolean onMenuItemClick(MenuItem item) {
					session.controlQueueTrack(trackid);
					return true;
				}
			});

		} catch (Exception e) {
			Log.w(TAG, "onCreateContextMenu:" + e.getMessage());
		}

	}

	public class SearchAdapter extends BaseAdapter implements TagListener,
			OnScrollListener {

		protected Context context;
		protected LayoutInflater inflater;

		protected Library library;
		protected String search;

		protected List<Response> results = new LinkedList<Response>();
		protected long totalResults = 1;

		public final View footerView;

		public SearchAdapter(Context context, Library library, String search) {
			this.context = context;
			this.inflater = (LayoutInflater) context
					.getSystemService(Context.LAYOUT_INFLATER_SERVICE);
			this.footerView = this.inflater.inflate(R.layout.item_fetch, null,
					false);

			this.library = library;
			this.search = search;

		}

		public void foundTag(String tag, Response resp) {
			// add a found search result to our list
			if (resp.containsKey("minm"))
				results.add(resp);
		}

		protected boolean firstFetch = true;
		protected boolean fetchRequested = false;

		public void searchDone() {
			// force update of cursor data sources
			resultsUpdated.sendEmptyMessage(firstFetch ? FORCE_TOP : -1);
			this.fetchRequested = false;
			this.firstFetch = false;
		}

		public Object getItem(int position) {
			if (position < results.size())
				return results.get(position);
			return null;
		}

		@Override
		public boolean hasStableIds() {
			return true;
		}

		public int getCount() {
			return results.size();
		}

		public long getItemId(int position) {
			return position;
		}

		public void triggerPage() {

			this.fetchRequested = true;

			// trigger fetch of next page of results if available
			if (this.totalResults > this.getCount()) {
				ThreadExecutor.runTask(new Runnable() {
					public void run() {
						try {
							Log.d(TAG,
									"getView() is triggering a new page to be loaded");
							int count = Integer.parseInt(backend.getPrefs()
									.getString(
											getResources().getString(
													R.string.pref_searchmax),
											"30"));
							totalResults = library.readSearch(
									SearchAdapter.this, search, getCount(),
									count);
							if (totalResults <= 0) {
								Log.w(TAG, "No Search Results Found!");
								resultsUpdated
										.sendEmptyMessage(NO_RESULTS_FOUND);
							} else {
								Log.w(TAG, String.format(
										"Search Results Found Count = %d",
										totalResults));
								// change our footer view to say no more results
								resultsUpdated.sendEmptyMessage(REMOVE_FOOTER);
							}
						} catch (Exception e) {
							Log.e(TAG, "Search Exception:" + e.getMessage());
						}
					}
				});
			}
		}

		public View getView(int position, View convertView, ViewGroup parent) {

			if (convertView == null)
				convertView = inflater.inflate(R.layout.item_album, parent,
						false);

			try {
				// otherwise show normal search result
				Response resp = (Response) this.getItem(position);

				String title = resp.getString("minm");
				String caption = String.format("%s - %s",
						resp.getString("asar"), resp.getString("asal"));

				((TextView) convertView.findViewById(android.R.id.text1))
						.setText(title);
				((TextView) convertView.findViewById(android.R.id.text2))
						.setText(caption);

				int itemId = (int) resp.getNumberLong("miid");
				ImageView icon = (ImageView) convertView.findViewById(android.R.id.icon);
				icon.setTag(Integer.valueOf(itemId));

				Bitmap cached = getCachedBitmap(itemId);
				if (cached != null) {
					icon.setImageBitmap(cached);
				} else {
					// blank out any current art first before loading
					icon.setImageBitmap(blank);
					loadPhoto(position, itemId);
				}

			} catch (Exception e) {
				Log.d(TAG, String.format("onCreate Error: %s", e.getMessage()));
			}

			return convertView;

		}

		public void onScroll(AbsListView view, int firstVisibleItem,
		                     int visibleItemCount, int totalItemCount) {
			// trigger more search results when hitting the last item
			if (this.fetchRequested)
				return;
			if (firstVisibleItem + visibleItemCount == totalItemCount)
				this.triggerPage();

		}

		public boolean scrolling = false;
		public Object scrollWait = new Object();

		public void onScrollStateChanged(AbsListView view, int scrollState) {
			if (scrollState == OnScrollListener.SCROLL_STATE_IDLE) {
				synchronized (scrollWait) {
					scrolling = false;
					scrollWait.notifyAll();
				}
			} else {
				synchronized (scrollWait) {
					scrolling = true;
				}
			}
		}

	}

	protected SparseArray<SoftReference<Bitmap>> memcache = new SparseArray<SoftReference<Bitmap>>();

	private Bitmap getCachedBitmap(int itemId) {
		synchronized (memcache) {
			SoftReference<Bitmap> ref = memcache.get(itemId);
			return ref != null ? ref.get() : null;
		}
	}

	private void loadPhoto(final int position, final int itemId) {
		ThreadExecutor.runTask(new Runnable() {
			@Override
			public void run() {
				Bitmap bitmap = null;
				try {
					// first check if we have an in-memory cache of this bitmap
					bitmap = getCachedBitmap(itemId);

					if (bitmap == null) {
						final SearchAdapter currentAdapter = adapter;
						final ListView currentList = list;
						if (currentAdapter == null || currentList == null) {
							return;
						}

						// if scrolling, wait until weve finished
						synchronized (currentAdapter.scrollWait) {
							while (currentAdapter.scrolling && !isFinishing() && !isDestroyed()) {
								currentAdapter.scrollWait.wait();
							}
						}
						if (isFinishing() || isDestroyed()) {
							return;
						}

						// dont bother fetching if weve left screen
						if (position < currentList.getFirstVisiblePosition()
								|| position > currentList.getLastVisiblePosition()) {
							return;
						}

						final Session currentSession = session;
						if (currentSession == null) {
							return;
						}

						// fetch the album cover from itunes
						bitmap = RequestHelper.requestThumbnail(currentSession, itemId);

						// if SOMEHOW (404, etc) this image was still null, then
						// save as blank
						if (bitmap == null) {
							bitmap = blank;
						}

						if (bitmap != null) {
							synchronized (memcache) {
								memcache.remove(itemId);
								memcache.put(itemId, new SoftReference<Bitmap>(bitmap));
							}
						}
					}
				} catch (Exception e) {
					Log.d(TAG, String.format("loadPhoto Error: %s", e.getMessage()));
				}

				if (bitmap == null) {
					return;
				}

				final Bitmap finalBitmap = bitmap;
				mainHandler.post(new Runnable() {
					@Override
					public void run() {
						try {
							if (isFinishing() || isDestroyed() || list == null) {
								return;
							}

							int firstVisible = list.getFirstVisiblePosition();
							int lastVisible = list.getLastVisiblePosition();
							if (position < firstVisible || position > lastVisible) {
								return;
							}

							int visible = position - firstVisible;
							View view = list.getChildAt(visible);
							if (view == null) {
								return;
							}
							ImageView icon = (ImageView) view.findViewById(android.R.id.icon);
							if (icon == null) {
								return;
							}
							Object tag = icon.getTag();
							if (!(tag instanceof Integer) || ((Integer) tag).intValue() != itemId) {
								return;
							}
							icon.setImageBitmap(finalBitmap);
						} catch (Exception e) {
							Log.w(TAG, String.format("loadPhoto UI Error: %s", e.getMessage()));
						}
					}
				});
			}
		});
	}

}
