Ponticello {
	classvar ponticello_addr, interpreter, <>project_directory;

	* attempt { |id, action|
		action.try { |error|
			Ponticello.sendMsg('/error', id, error.what);
			error.reportError;
		}
	}

	* respond { |address, handler|
		^OSCdef(address, { arg msg;
			fork {
				Ponticello.attempt(-1) {
					handler.value(*msg.drop(1));
				}
			}
		}, address).permanent_(true);
	}

	* respondId { |address, handler|
		^OSCdef(address, { arg msg;
			fork {
				handler.value(*msg.drop(1));
			}
		}, address).permanent_(true);
	}

	* respondResult { |address, handler|
		^OSCdef(address, { arg msg;
			fork {
				var id = msg[1];
				Ponticello.attempt(id) {
					var result = handler.value(*msg.drop(2));
					Ponticello.sendMsg('/reply', id, result);
				}
			}
		}, address).permanent_(true);
	}

	* sendMsg { |... args|
		ponticello_addr.sendMsg(*args);
	}

	* eval { |id, code|
		var fct = thisProcess.interpreter.compile(code.asString);
		if (fct == nil) {
			Ponticello.sendMsg('/error', id, "Compilation error");
		} {
			Ponticello.attempt(id) {
				var answer = fct.value;
				Ponticello.sendMsg('/reply', id, answer.asString);
			}
		}
    }

	* run { |code|
		var fct = thisProcess.interpreter.compile(code.asString);
		if (fct == nil) {
			Ponticello.sendMsg('/error', -1, "Compilation error");
		} {
			Ponticello.attempt(id: -1, action: fct)
		}
	}

	* send_classes {
		var i = 0, chunkSize = 100;
		var classes = Class.allClasses.select { |cls|
			cls.name.asString.beginsWith("Meta_").not
		};
		while { i < classes.size } {
			var chunk = classes.copyRange(i, i + chunkSize - 1).collect(_.name);
			Ponticello.sendMsg('/classes', *chunk);
			i = i + chunkSize;
		};
		Ponticello.sendMsg('/classes_finished');
	}

	* run_scripts {
		postln("RUN SCRIPTS");
		PathName(project_directory +/+ "scripts").filesDo { |f|
			if (f.extension == "scd") {
				f.postln;
				thisProcess.interpreter.executeFile(f.fullPath);
			}
		}
	}

	* doOnStartUp {
		if (Server.local.hasBooted.not) {
			ServerTree.add {
				AudioNodeOrder.clear;
				Ponticello.sendMsg('/cleared');
			};
			ServerBoot.add {
				PonticelloPlayback.init;
				fork {
					1.wait;
					VSTPlugin.search(verbose: false, action: { Ponticello.sendMsg('/booted') });
				};
			};

			DefaultSynthDefs.addAll;

			Ponticello.respond('/save_plugin_state', VSTPluginFlow.savePluginState(_, _));
			Ponticello.respond('/send_classes') { this.send_classes };
			Ponticello.respond('/run', this.run(_));
			Ponticello.respondId('/eval', this.eval(_, _));
			Ponticello.respondId('/schedule', PonticelloPlayback.schedule(_, _, _, _, _, _));
			Ponticello.respond('/set_time_warp', PonticelloPlayback.set_time_warp(_, _));
			Ponticello.respond('/start_play', PonticelloPlayback.start_play(_, _, _));
			Ponticello.respond('/pause_play', PonticelloPlayback.pause_play(_));

			postf("Successfully setup OSC handling. Replying to % \n", ponticello_addr);
			Ponticello.sendMsg('/ready');
		}
	}

	* initClass {
		ponticello_addr = NetAddr("localhost", 7775);
		StartUp.add(this);
	}
}